package cd.immo.api.service;

import cd.immo.api.dto.*;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.User;
import cd.immo.api.enums.PropertyStatus;
import cd.immo.api.enums.Role;
import cd.immo.api.enums.TransactionType;
import cd.immo.api.exception.*;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.PropertyRepository;
import cd.immo.api.repository.UserRepository;
import cd.immo.api.repository.VisitRequestRepository;
import cd.immo.api.enums.VisitRequestStatus;
import cd.immo.api.entity.VisitRequest;
import cd.immo.api.event.PropertyPublishedEvent;
import org.springframework.context.ApplicationEventPublisher;
import cd.immo.api.specification.PropertySpecifications;
import cd.immo.api.storage.StorageService;
import cd.immo.api.storage.TransactionalFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static cd.immo.api.enums.PropertyStatus.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PropertyService {

    /** Transitions de statut autorisées (les règles de droits sont appliquées dans changeStatus). */
    private static final Map<PropertyStatus, Set<PropertyStatus>> TRANSITIONS = Map.of(
            PENDING, Set.of(PUBLISHED, REJECTED),
            PUBLISHED, Set.of(RESERVED, SOLD, RENTED, REJECTED),
            RESERVED, Set.of(PUBLISHED, SOLD, RENTED),
            REJECTED, Set.of(PENDING),
            SOLD, Set.of(),
            RENTED, Set.of());

    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final EntityMapper mapper;
    private final StorageService storage;
    private final VisitRequestRepository visitRequestRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher events;

    // ------------------------------------------------------------------ lecture

    /** Recherche publique : uniquement les annonces PUBLISHED. */
    public PageResponse<PropertyResponse> search(PropertySearchCriteria criteria, Pageable pageable) {
        Specification<Property> spec = PropertySpecifications.hasStatus(PUBLISHED)
                .and(PropertySpecifications.withCriteria(criteria));
        return toPage(spec, pageable);
    }

    /** Détail : les annonces PENDING / REJECTED ne sont visibles que par leur propriétaire et les administrateurs. */
    public PropertyResponse getById(Long id, User viewer) {
        Property property = findOrThrow(id);
        if (!isPubliclyVisible(property) && !canManage(property, viewer)) {
            throw new ResourceNotFoundException("Annonce", id);
        }
        return mapper.toPropertyResponse(property);
    }

    public PageResponse<PropertyResponse> findMine(User user, PropertyStatus status, Pageable pageable) {
        Specification<Property> spec = PropertySpecifications.ownedBy(user.getId())
                .and(PropertySpecifications.hasStatus(status));
        return toPage(spec, pageable);
    }

    /** Vue administrateur : toutes les annonces, filtrables par statut (ex. PENDING = file de modération). */
    public PageResponse<PropertyResponse> findForModeration(PropertyStatus status, PropertySearchCriteria criteria,
                                                            Pageable pageable) {
        Specification<Property> spec = PropertySpecifications.hasStatus(status)
                .and(PropertySpecifications.withCriteria(criteria));
        return toPage(spec, pageable);
    }

    // ------------------------------------------------------------------ écriture

    @Transactional
    public PropertyResponse create(PropertyRequest request, User principal) {
        User owner = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", principal.getId()));
        Property property = mapper.toProperty(request, owner);
        // Les annonces des administrateurs sont publiées directement, les autres passent par la modération.
        property.setStatus(owner.getRole() == Role.ADMIN ? PUBLISHED : PENDING);
        if (property.getStatus() == PUBLISHED) {
            property.setPublishedAt(LocalDateTime.now());
        }
        Property saved = propertyRepository.save(property);
        if (saved.getStatus() == PENDING) {
            notificationService.propertyPendingReview(saved);
        } else {
            events.publishEvent(new PropertyPublishedEvent(saved.getId()));
        }
        return mapper.toPropertyResponse(saved);
    }

    @Transactional
    public PropertyResponse update(Long id, PropertyRequest request, User user) {
        Property property = findOrThrow(id);
        requireManage(property, user);
        if (property.getStatus() == SOLD || property.getStatus() == RENTED) {
            throw new InvalidStatusTransitionException("Une annonce vendue ou louée ne peut plus être modifiée.");
        }
        mapper.updateProperty(property, request);
        // Un propriétaire qui corrige une annonce rejetée la soumet à nouveau à la modération.
        if (property.getStatus() == REJECTED && user.getRole() != Role.ADMIN) {
            property.setStatus(PENDING);
            property.setRejectionReason(null);
            notificationService.propertyPendingReview(property);
        }
        return mapper.toPropertyResponse(property);
    }
    /**
     * Annonce modifiable par cet utilisateur : propriétaire ou ADMIN, et ni vendue ni louée.
     * Utilisé aussi par {@link PropertyPhotoService}.
     */
    public Property findEditable(Long id, User user) {
        Property property = findOrThrow(id);
        requireManage(property, user);
        if (property.getStatus() == SOLD || property.getStatus() == RENTED) {
            throw new InvalidStatusTransitionException("Une annonce vendue ou louée ne peut plus être modifiée.");
        }
        return property;
    }

    @Transactional
    public PropertyResponse changeStatus(Long id, PropertyStatusRequest request, User user) {
        Property property = findOrThrow(id);
        requireManage(property, user);

        PropertyStatus current = property.getStatus();
        PropertyStatus target = request.status();
        boolean admin = user.getRole() == Role.ADMIN;

        if (!TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            throw new InvalidStatusTransitionException(current, target);
        }
        // Valider (PENDING → PUBLISHED) ou rejeter une annonce est réservé aux administrateurs.
        boolean moderationAction = target == REJECTED || (current == PENDING && target == PUBLISHED);
        if (moderationAction && !admin) {
            throw new ForbiddenOperationException("Seul un administrateur peut valider ou rejeter une annonce.");
        }
        if (target == REJECTED && (request.reason() == null || request.reason().isBlank())) {
            throw new BadRequestException("REASON_REQUIRED", "Un motif est obligatoire pour rejeter une annonce.");
        }
        if (target == SOLD && property.getTransactionType() != TransactionType.SALE) {
            throw new BadRequestException("INVALID_TRANSACTION",
                    "Seule une annonce de vente peut être marquée comme vendue.");
        }
        if (target == RENTED && property.getTransactionType() != TransactionType.RENT) {
            throw new BadRequestException("INVALID_TRANSACTION",
                    "Seule une annonce de location peut être marquée comme louée.");
        }

        if (current == PENDING && target == PUBLISHED) {
            property.setPublishedAt(LocalDateTime.now());
        }
        property.setStatus(target);
        property.setRejectionReason(target == REJECTED ? request.reason().trim() : null);
        if (target == SOLD || target == RENTED) {
            EnumSet<VisitRequestStatus> active = EnumSet.of(VisitRequestStatus.PENDING, VisitRequestStatus.ACCEPTED);
            List<VisitRequest> cancelled = visitRequestRepository.findByPropertyIdAndStatusIn(property.getId(), active);
            visitRequestRepository.cancelActiveForProperty(property.getId(), active,
                    target == SOLD ? "Le bien a été vendu." : "Le bien a été loué.", LocalDateTime.now());
            notificationService.visitsCancelledByAvailability(property, cancelled);
        }
        if (current == PENDING && target == PUBLISHED) {
            notificationService.propertyPublished(property, user);
            events.publishEvent(new PropertyPublishedEvent(property.getId()));
        } else if (target == REJECTED) {
            notificationService.propertyRejected(property, user);
        } else if (current == REJECTED && target == PENDING) {
            notificationService.propertyPendingReview(property);
        }
        return mapper.toPropertyResponse(property);
    }

    @Transactional
    public void delete(Long id, User user) {
        Property property = findOrThrow(id);
        requireManage(property, user);
        boolean closed = property.getStatus() == SOLD || property.getStatus() == RENTED;
        if (closed && user.getRole() != Role.ADMIN) {
            throw new ForbiddenOperationException(
                    "Seul un administrateur peut supprimer une annonce vendue ou louée.");
        }
        List<String> files = property.getPhotos().stream()
                .flatMap(ph -> Stream.of(ph.getStorageKey(), ph.getThumbnailKey()))
                .toList();
        propertyRepository.delete(property);
        // Fichiers supprimés seulement si la suppression en base est validée.
        TransactionalFiles.deleteAfterCommit(storage, files);
    }

    // ------------------------------------------------------------------ utilitaires

    private PageResponse<PropertyResponse> toPage(Specification<Property> spec, Pageable pageable) {
        return PageResponse.of(propertyRepository.findAll(spec, pageable).map(mapper::toPropertyResponse));
    }

    /** Une annonce PENDING ou REJECTED n'est pas visible du public. */
    public static boolean isPubliclyVisible(Property property) {
        return property.getStatus() != PENDING && property.getStatus() != REJECTED;
    }

    private Property findOrThrow(Long id) {
        return propertyRepository.findWithOwnerById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce", id));
    }

    private boolean canManage(Property property, User user) {
        return user != null
                && (user.getRole() == Role.ADMIN || property.getOwner().getId().equals(user.getId()));
    }

    private void requireManage(Property property, User user) {
        if (!canManage(property, user)) {
            throw new ForbiddenOperationException("Vous n'êtes pas autorisé à modifier cette annonce.");
        }
    }
}
