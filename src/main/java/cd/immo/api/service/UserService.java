package cd.immo.api.service;

import cd.immo.api.dto.*;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.PropertyPhoto;
import cd.immo.api.entity.User;
import cd.immo.api.enums.Role;
import cd.immo.api.exception.*;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.DeviceTokenRepository;
import cd.immo.api.repository.FavoriteRepository;
import cd.immo.api.repository.NotificationRepository;
import cd.immo.api.repository.PropertyRepository;
import cd.immo.api.repository.RefreshTokenRepository;
import cd.immo.api.repository.SavedSearchRepository;
import cd.immo.api.repository.UserRepository;
import cd.immo.api.repository.VisitRequestRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import cd.immo.api.security.GoogleTokenVerifier;
import cd.immo.api.storage.ImageService;
import cd.immo.api.storage.StorageService;
import cd.immo.api.storage.TransactionalFiles;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityMapper mapper;
    private static final int PROFILE_PHOTO_SIZE = 512;

    private final ImageService imageService;
    private final StorageService storage;
    private final RefreshTokenService refreshTokenService;
    private final PropertyRepository propertyRepository;
    private final FavoriteRepository favoriteRepository;
    private final VisitRequestRepository visitRequestRepository;
    private final SavedSearchRepository savedSearchRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final NotificationRepository notificationRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final GoogleTokenVerifier googleTokenVerifier;

    /** @param allowAdminRole true uniquement pour la création par un administrateur */
    @Transactional
    public User createUser(RegisterRequest req, boolean allowAdminRole) {
        if (req.role() == Role.ADMIN && !allowAdminRole) {
            throw new ForbiddenOperationException("L'inscription avec le rôle ADMIN n'est pas autorisée.");
        }
        String email = req.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (existing.getGoogleId() != null) {
                throw new EmailRegisteredWithGoogleException();
            }
            throw new EmailAlreadyUsedException(email);
        });
        User user = User.builder()
                .firstName(req.firstName().trim())
                .lastName(req.lastName().trim())
                .email(email)
                .phone(req.phone())
                .password(passwordEncoder.encode(req.password()))
                .role(req.role())
                .build();
        return userRepository.save(user);
    }

    @Transactional
    public UserResponse createUserAsAdmin(RegisterRequest req) {
        return mapper.toUserResponse(createUser(req, true));
    }

    public UserResponse getById(Long id) {
        return mapper.toUserResponse(findById(id));
    }

    public UserResponse getCurrent(User principal) {
        return mapper.toUserResponse(findById(principal.getId()));
    }

    @Transactional
    public UserResponse updateProfile(User principal, UpdateProfileRequest req) {
        User user = findById(principal.getId());
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setPhone(req.phone());
        return mapper.toUserResponse(user);
    }

    /** Termine l'inscription d'un compte créé avec Google. Le type de compte ne se choisit qu'une seule fois. */
    @Transactional
    public UserResponse completeProfile(User principal, CompleteProfileRequest req) {
        User user = findById(principal.getId());
        if (user.isProfileCompleted()) {
            throw new ConflictException("PROFILE_ALREADY_COMPLETED", "Votre profil est déjà complété.");
        }
        if (req.role() == Role.ADMIN) {
            throw new ForbiddenOperationException("Le rôle ADMIN ne peut pas être choisi.");
        }
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setPhone(req.phone());
        user.setRole(req.role());
        user.setProfileCompleted(true);
        return mapper.toUserResponse(user);
    }

    /**
     * Change le mot de passe et ferme toutes les sessions existantes (jetons d'accès et refresh tokens).
     *
     * @return l'utilisateur à jour, pour lui émettre de nouveaux jetons
     */
    @Transactional
    public User changePassword(User principal, ChangePasswordRequest req) {
        User user = findById(principal.getId());
        if (!user.isPasswordSet()) {
            throw new BadRequestException("PASSWORD_NOT_SET", "Ce compte utilise la connexion avec Google, sans mot de passe.");
        }
        if (!passwordEncoder.matches(req.currentPassword(), user.getPassword())) {
            throw new BadRequestException("INVALID_PASSWORD", "Le mot de passe actuel est incorrect.");
        }
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        user.revokeIssuedTokens();
        refreshTokenService.revokeAll(user);
        return user;
    }

    /** Supprime le compte et ses données ; les fichiers sont supprimés uniquement après le commit. */
    @Transactional
    public void deleteAccount(User principal, DeleteAccountRequest request) {
        User user = findById(principal.getId());
        confirmIdentity(user, request);

        List<Property> properties = propertyRepository.findByOwnerId(user.getId());
        List<Long> propertyIds = properties.stream().map(Property::getId).toList();
        List<String> fileKeys = new ArrayList<>();
        storage.keyOf(user.getProfilePhotoUrl()).ifPresent(fileKeys::add);
        for (Property property : properties) {
            if (property.getPhotos() != null) {
                for (PropertyPhoto photo : property.getPhotos()) {
                    fileKeys.add(photo.getStorageKey());
                    fileKeys.add(photo.getThumbnailKey());
                }
            }
            if (property.getLegacyPhotoUrls() != null) {
                property.getLegacyPhotoUrls().stream()
                        .map(storage::keyOf)
                        .flatMap(java.util.Optional::stream)
                        .forEach(fileKeys::add);
            }
        }

        // Supprimer d'abord les références qui bloqueraient la suppression des propriétés ou de l'utilisateur.
        visitRequestRepository.deleteByRequesterId(user.getId());
        favoriteRepository.deleteByUserId(user.getId());
        if (!propertyIds.isEmpty()) {
            visitRequestRepository.deleteByPropertyIdIn(propertyIds);
            favoriteRepository.deleteByPropertyIdIn(propertyIds);
        }
        savedSearchRepository.deleteByUserId(user.getId());
        refreshTokenRepository.deleteByUserId(user.getId());
        notificationRepository.deleteByRecipientId(user.getId());
        deviceTokenRepository.deleteByUserId(user.getId());
        propertyRepository.deleteAll(properties);
        userRepository.delete(user);

        TransactionalFiles.deleteAfterCommit(storage, fileKeys);
    }

    /** Photo de profil : redimensionnée à 512 px, en JPEG sans métadonnées. L'ancienne est supprimée après commit. */
    @Transactional
    public UserResponse updateProfilePhoto(User principal, MultipartFile file) {
        User user = findById(principal.getId());
        ImageService.ProcessedImage image = imageService.process(file, PROFILE_PHOTO_SIZE, null);
        String key = "profiles/user-" + user.getId() + "-" + UUID.randomUUID() + ImageService.ProcessedImage.EXTENSION;
        storage.save(key, image.content());
        TransactionalFiles.deleteOnRollback(storage, List.of(key));
        String previous = user.getProfilePhotoUrl();
        user.setProfilePhotoUrl(storage.url(key));
        storage.keyOf(previous).ifPresent(k -> TransactionalFiles.deleteAfterCommit(storage, List.of(k)));
        return mapper.toUserResponse(user);
    }

    @Transactional
    public UserResponse deleteProfilePhoto(User principal) {
        User user = findById(principal.getId());
        storage.keyOf(user.getProfilePhotoUrl())
                .ifPresent(k -> TransactionalFiles.deleteAfterCommit(storage, List.of(k)));
        user.setProfilePhotoUrl(null);
        return mapper.toUserResponse(user);
    }

    public PageResponse<UserResponse> search(Role role, String keyword, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("firstName")), like),
                        cb.like(cb.lower(root.get("lastName")), like),
                        cb.like(cb.lower(root.get("email")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return PageResponse.of(userRepository.findAll(spec, pageable).map(mapper::toUserResponse));
    }

    @Transactional
    public UserResponse changeRole(Long id, Role role, User actor) {
        if (actor.getId().equals(id)) {
            throw new ForbiddenOperationException("Vous ne pouvez pas modifier votre propre rôle.");
        }
        User user = findById(id);
        user.setRole(role);
        return mapper.toUserResponse(user);
    }

    @Transactional
    public UserResponse setEnabled(Long id, boolean enabled, User actor) {
        if (actor.getId().equals(id)) {
            throw new ForbiddenOperationException("Vous ne pouvez pas désactiver votre propre compte.");
        }
        User user = findById(id);
        user.setEnabled(enabled);
        if (!enabled) {
            // Coupe immédiatement toutes les sessions du compte désactivé.
            user.revokeIssuedTokens();
            refreshTokenService.revokeAll(user);
        }
        return mapper.toUserResponse(user);
    }

    /** Suppression du compte : mot de passe actuel, ou nouvelle connexion Google si le compte n'a pas de mot de passe. */
    private void confirmIdentity(User user, DeleteAccountRequest request) {
        if (user.isPasswordSet()) {
            if (request.currentPassword() == null
                    || !passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
                throw new UnauthorizedException("INVALID_PASSWORD", "Le mot de passe actuel est incorrect.");
            }
            return;
        }
        if (request.googleIdToken() == null || request.googleIdToken().isBlank()) {
            throw new BadRequestException("GOOGLE_CONFIRMATION_REQUIRED",
                    "Confirmez votre identité avec Google pour supprimer ce compte.");
        }
        if (!googleTokenVerifier.verify(request.googleIdToken()).subject().equals(user.getGoogleId())) {
            throw new UnauthorizedException("GOOGLE_ACCOUNT_MISMATCH",
                    "Ce compte Google n'est pas celui de votre compte Immo CD.");
        }
    }

    private User findById(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
    }
}
