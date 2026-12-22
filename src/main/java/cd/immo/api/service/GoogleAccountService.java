package cd.immo.api.service;

import cd.immo.api.entity.User;
import cd.immo.api.enums.Role;
import cd.immo.api.exception.ConflictException;
import cd.immo.api.exception.UnauthorizedException;
import cd.immo.api.repository.UserRepository;
import cd.immo.api.security.GoogleIdentity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Retrouve, relie ou crée le compte Immo CD correspondant à une identité Google vérifiée. */
@Service
@RequiredArgsConstructor
@Slf4j
public class GoogleAccountService {

    private static final int NAME_MAX = 100;
    private static final int PHOTO_URL_MAX = 500;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    /** Compte déjà relié à cette identité, ou compte de même e-mail (alors relié) ; vide si aucun n'existe. */
    @Transactional
    public Optional<User> findOrLink(GoogleIdentity identity) {
        requireVerifiedEmail(identity);
        Optional<User> known = userRepository.findByGoogleId(identity.subject());
        if (known.isPresent()) {
            return known;
        }
        return userRepository.findByEmailIgnoreCase(identity.email()).map(user -> link(user, identity));
    }

    /** Crée un compte sans mot de passe ; le type de compte et le téléphone sont demandés juste après. */
    @Transactional
    public User create(GoogleIdentity identity) {
        requireVerifiedEmail(identity);
        String firstName = truncate(identity.firstName(), NAME_MAX);
        return userRepository.save(User.builder()
                .firstName(firstName.isEmpty() ? truncate(identity.email().split("@")[0], NAME_MAX) : firstName)
                .lastName(truncate(identity.lastName(), NAME_MAX))
                .email(identity.email())
                .password(unusablePassword())
                .passwordSet(false)
                .googleId(identity.subject())
                .profilePhotoUrl(photoOf(identity))
                .profileCompleted(false)
                .role(Role.TENANT)
                .build());
    }

    /**
     * Relie Google à un compte créé avec un mot de passe. L'inscription classique ne vérifie pas l'e-mail :
     * quelqu'un d'autre a pu créer ce compte avec cette adresse. L'ancien mot de passe et les sessions ouvertes
     * sont donc annulés, et seul le propriétaire de l'adresse garde l'accès.
     */
    private User link(User user, GoogleIdentity identity) {
        if (user.getGoogleId() != null) {
            throw new ConflictException("GOOGLE_ACCOUNT_MISMATCH",
                    "Cette adresse e-mail est déjà reliée à un autre compte Google.");
        }
        if (!identity.ownsEmail()) {
            throw new ConflictException("GOOGLE_LINK_REFUSED",
                    "Un compte existe déjà avec cette adresse. Connectez-vous avec votre e-mail et votre mot de passe.");
        }
        user.setGoogleId(identity.subject());
        user.setPassword(unusablePassword());
        user.setPasswordSet(false);
        if (user.getProfilePhotoUrl() == null) {
            user.setProfilePhotoUrl(photoOf(identity));
        }
        user.revokeIssuedTokens();
        refreshTokenService.revokeAll(user);
        log.info("Compte {} relié à Google.", user.getId());
        return user;
    }

    private static void requireVerifiedEmail(GoogleIdentity identity) {
        if (!identity.emailVerified()) {
            throw new UnauthorizedException("GOOGLE_EMAIL_NOT_VERIFIED",
                    "L'adresse e-mail de ce compte Google n'est pas vérifiée.");
        }
    }

    /** La colonne « password » est obligatoire : on y met le hachage d'une valeur aléatoire que personne ne connaît. */
    private String unusablePassword() {
        return passwordEncoder.encode(UUID.randomUUID().toString());
    }

    private static String photoOf(GoogleIdentity identity) {
        String url = identity.pictureUrl();
        return url != null && url.startsWith("https://") && url.length() <= PHOTO_URL_MAX ? url : null;
    }

    private static String truncate(String value, int max) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
