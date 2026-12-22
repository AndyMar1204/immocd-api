package cd.immo.api.service;

import cd.immo.api.dto.*;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.User;
import cd.immo.api.entity.VisitRequest;
import cd.immo.api.enums.PropertyStatus;
import cd.immo.api.enums.Role;
import cd.immo.api.enums.TransactionType;
import cd.immo.api.enums.VisitRequestStatus;
import cd.immo.api.exception.*;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.PropertyRepository;
import cd.immo.api.repository.UserRepository;
import cd.immo.api.repository.VisitRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

/** Demandes de visite : faites par un locataire (location) ou un acheteur (vente), traitées par le propriétaire. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VisitRequestService {

    private static final EnumSet<VisitRequestStatus> ACTIVE = EnumSet.of(VisitRequestStatus.PENDING, VisitRequestStatus.ACCEPTED);

    private final VisitRequestRepository visitRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final EntityMapper mapper;
    private final NotificationService notificationService;

    // ------------------------------------------------------------------ création

    @Transactional
    public VisitRequestResponse create(User user, Long propertyId, VisitRequestCreateRequest req) {
        Property property = propertyRepository.findWithOwnerById(propertyId)
                .filter(PropertyService::isPubliclyVisible)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce", propertyId));
        if (property.getStatus() != PropertyStatus.PUBLISHED) {
            throw new ConflictException("PROPERTY_NOT_AVAILABLE",
                    "Ce bien n'est plus disponible : il est réservé, vendu ou loué.");
        }
        if (property.getOwner().getId().equals(user.getId())) {
            throw new ForbiddenOperationException("Vous ne pouvez pas demander la visite de votre propre annonce.");
        }
        if (user.getRole() == Role.TENANT && property.getTransactionType() != TransactionType.RENT) {
            throw new BadRequestException("TRANSACTION_MISMATCH",
                    "Un locataire ne peut demander la visite que d'un bien proposé en location.");
        }
        if (user.getRole() == Role.BUYER && property.getTransactionType() != TransactionType.SALE) {
            throw new BadRequestException("TRANSACTION_MISMATCH",
                    "Un acheteur ne peut demander la visite que d'un bien proposé à la vente.");
        }
        if (visitRepository.existsByPropertyIdAndRequesterIdAndStatusIn(propertyId, user.getId(), ACTIVE)) {
            throw new ConflictException("VISIT_ALREADY_REQUESTED",
                    "Vous avez déjà une demande de visite en cours pour ce bien.");
        }
        VisitRequest visit = visitRepository.save(VisitRequest.builder()
                .property(property)
                .requester(userRepository.findById(user.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", user.getId())))
                .preferredAt(req.preferredAt())
                .message(trimToNull(req.message()))
                .build());
        notificationService.visitRequested(visit);
        return toResponse(visit, user);
    }

    // ------------------------------------------------------------------ lecture

    /** Demandes que j'ai faites (locataire / acheteur). */
    public PageResponse<VisitRequestResponse> findMine(User user, VisitRequestStatus status, Pageable pageable) {
        Specification<VisitRequest> spec = requestedBy(user.getId()).and(hasStatus(status));
        return PageResponse.of(visitRepository.findAll(spec, pageable).map(v -> toResponse(v, user)));
    }

    /** Demandes reçues sur mes annonces (propriétaire) ; un ADMIN voit toutes les demandes. */
    public PageResponse<VisitRequestResponse> findReceived(User user, VisitRequestStatus status, Long propertyId,
                                                           Pageable pageable) {
        Specification<VisitRequest> spec = hasStatus(status).and(forProperty(propertyId));
        if (user.getRole() != Role.ADMIN) {
            spec = spec.and(ownedBy(user.getId()));
        }
        return PageResponse.of(visitRepository.findAll(spec, pageable).map(v -> toResponse(v, user)));
    }

    public VisitRequestResponse get(Long id, User user) {
        VisitRequest visit = findVisibleOrThrow(id, user);
        return toResponse(visit, user);
    }

    // ------------------------------------------------------------------ transitions

    @Transactional
    public VisitRequestResponse changeStatus(Long id, User user, VisitRequestStatusRequest req) {
        VisitRequest visit = findVisibleOrThrow(id, user);
        VisitRequestStatus target = req.status();
        if (!allowedTransitions(visit, user).contains(target)) {
            throw new InvalidStatusTransitionException("Action impossible : demande " + visit.getStatus()
                    + " → " + target + " non autorisée pour vous.");
        }
        boolean ownerSide = isOwnerOrAdmin(visit, user);
        if (target == VisitRequestStatus.ACCEPTED) {
            LocalDateTime date = req.confirmedAt() != null ? req.confirmedAt() : visit.getPreferredAt();
            if (!date.isAfter(LocalDateTime.now())) {
                throw new BadRequestException("VISIT_DATE_PASSED",
                        "La date souhaitée est passée : proposez une nouvelle date (confirmedAt).");
            }
            visit.setConfirmedAt(date);
        }
        if (ownerSide && req.message() != null) {
            visit.setOwnerMessage(trimToNull(req.message()));
        }
        visit.setStatus(target);
        notificationService.visitStatusChanged(visit, user);
        return toResponse(visit, user);
    }

    // ------------------------------------------------------------------ utilitaires

    private VisitRequest findVisibleOrThrow(Long id, User user) {
        return visitRepository.findWithDetailsById(id)
                .filter(v -> isRequester(v, user) || isOwnerOrAdmin(v, user))
                .orElseThrow(() -> new ResourceNotFoundException("Demande de visite", id));
    }

    private VisitRequestResponse toResponse(VisitRequest v, User viewer) {
        boolean ownerSide = isOwnerOrAdmin(v, viewer);
        boolean ownerContactVisible = ownerSide
                || v.getStatus() == VisitRequestStatus.ACCEPTED || v.getStatus() == VisitRequestStatus.COMPLETED;
        return new VisitRequestResponse(
                v.getId(),
                mapper.toPropertySummary(v.getProperty()),
                mapper.toContactSummary(v.getRequester(), true),
                mapper.toContactSummary(v.getProperty().getOwner(), ownerContactVisible),
                v.getStatus(),
                v.getPreferredAt(),
                v.getConfirmedAt(),
                v.getMessage(),
                v.getOwnerMessage(),
                allowedTransitions(v, viewer),
                v.getCreatedAt(),
                v.getUpdatedAt());
    }

    private static List<VisitRequestStatus> allowedTransitions(VisitRequest v, User user) {
        return VisitRequestPolicy.allowedTransitions(v.getStatus(), isRequester(v, user), isOwnerOrAdmin(v, user));
    }

    private static boolean isRequester(VisitRequest v, User user) {
        return v.getRequester().getId().equals(user.getId());
    }

    private static boolean isOwnerOrAdmin(VisitRequest v, User user) {
        return user.getRole() == Role.ADMIN || v.getProperty().getOwner().getId().equals(user.getId());
    }

    private static Specification<VisitRequest> requestedBy(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("requester").get("id"), userId);
    }

    private static Specification<VisitRequest> ownedBy(Long ownerId) {
        return (root, query, cb) -> cb.equal(root.get("property").get("owner").get("id"), ownerId);
    }

    private static Specification<VisitRequest> forProperty(Long propertyId) {
        return (root, query, cb) -> propertyId == null ? null : cb.equal(root.get("property").get("id"), propertyId);
    }

    private static Specification<VisitRequest> hasStatus(VisitRequestStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
