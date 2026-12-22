package cd.immo.api.service;

import cd.immo.api.dto.*;
import cd.immo.api.entity.PropertyDemand;
import cd.immo.api.entity.User;
import cd.immo.api.enums.*;
import cd.immo.api.exception.*;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.IdCount;
import cd.immo.api.repository.PropertyDemandRepository;
import cd.immo.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** Demandes de biens : déposées par un locataire ou un acheteur, validées par un ADMIN, vues par les annonceurs. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class DemandService {

    static final int MAX_OPEN_PER_USER = 5;

    private final PropertyDemandRepository demandRepository;
    private final UserRepository userRepository;
    private final EntityMapper mapper;
    private final NotificationService notificationService;

    // ------------------------------------------------------------------ demandeur

    @Transactional
    public DemandResponse create(User user, DemandCreateRequest req) {
        if (demandRepository.countOpen(user.getId(), DemandStatus.PENDING, DemandStatus.ACTIVE, LocalDateTime.now())
                >= MAX_OPEN_PER_USER) {
            throw new ConflictException("DEMAND_LIMIT", "Vous avez déjà " + MAX_OPEN_PER_USER
                    + " demandes en cours. Fermez-en une pour en laisser une nouvelle.");
        }
        PropertyDemand demand = demandRepository.save(PropertyDemand.builder()
                .requester(userRepository.findById(user.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", user.getId())))
                .transactionType(req.transactionType())
                .propertyType(req.propertyType())
                .city(req.city().trim())
                .neighborhood(trimToNull(req.neighborhood()))
                .maxBudget(req.maxBudget())
                .currency(req.currency() != null ? req.currency() : CurrencyCode.USD)
                .minBedrooms(req.minBedrooms())
                .description(trimToNull(req.description()))
                .deadline(req.deadline())
                .build());
        notificationService.demandPendingReview(demand);
        return toResponse(demand, user, 0);
    }

    public PageResponse<DemandResponse> findMine(User user, Pageable pageable) {
        return toPage((root, query, cb) -> cb.equal(root.get("requester").get("id"), user.getId()),
                sorted(pageable, Sort.by(Sort.Direction.DESC, "createdAt", "id")), user);
    }

    /** Prolonge une demande active ou terminée. Elle a déjà été validée et n'a pas changé : pas de nouvelle modération. */
    @Transactional
    public DemandResponse extend(Long id, User user, DemandDeadline deadline) {
        PropertyDemand demand = findVisibleOrThrow(id, user);
        LocalDateTime now = LocalDateTime.now();
        if (!DemandPolicy.canExtend(demand.effectiveStatus(now), isRequester(demand, user))) {
            throw new InvalidStatusTransitionException("Cette demande ne peut pas être prolongée.");
        }
        if (!deadline.expiresFrom(now).isAfter(demand.getExpiresAt())) {
            throw new ConflictException("DEADLINE_TOO_SHORT",
                    "Votre demande est déjà ouverte plus longtemps. Choisissez un délai plus long.");
        }
        demand.open(deadline, now);
        return withCount(demand, user);
    }

    // ------------------------------------------------------------------ annonceurs et administrateurs

    /**
     * Demandes visibles des annonceurs. Le tri est imposé : trier sur une colonne du demandeur permettrait de
     * deviner ses coordonnées.
     */
    public PageResponse<DemandResponse> findActive(User user, String city, TransactionType transactionType,
                                                   PropertyType propertyType, Pageable pageable) {
        LocalDateTime now = LocalDateTime.now();
        Specification<PropertyDemand> spec = (root, query, cb) -> cb.and(
                cb.equal(root.get("status"), DemandStatus.ACTIVE), cb.greaterThan(root.get("expiresAt"), now));
        if (city != null && !city.isBlank()) {
            spec = spec.and((root, query, cb) ->
                    cb.equal(cb.lower(root.get("city")), city.trim().toLowerCase()));
        }
        if (transactionType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("transactionType"), transactionType));
        }
        if (propertyType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("propertyType"), propertyType));
        }
        return toPage(spec, sorted(pageable, Sort.by(Sort.Direction.DESC, "publishedAt", "id")), user);
    }

    /** Vue administrateur ; la file d'attente commence par les plus anciennes. */
    public PageResponse<DemandResponse> findForModeration(User admin, DemandStatus status, Pageable pageable) {
        LocalDateTime now = LocalDateTime.now();
        Specification<PropertyDemand> spec = (root, query, cb) -> {
            if (status == null) {
                return null;
            }
            // Délai dépassé mais tâche planifiée pas encore passée : à classer dans « terminées ».
            return switch (status) {
                case ACTIVE -> cb.and(cb.equal(root.get("status"), status), cb.greaterThan(root.get("expiresAt"), now));
                case EXPIRED -> cb.or(cb.equal(root.get("status"), status),
                        cb.and(cb.equal(root.get("status"), DemandStatus.ACTIVE),
                                cb.lessThanOrEqualTo(root.get("expiresAt"), now)));
                default -> cb.equal(root.get("status"), status);
            };
        };
        Sort.Direction direction = status == DemandStatus.PENDING ? Sort.Direction.ASC : Sort.Direction.DESC;
        return toPage(spec, sorted(pageable, Sort.by(direction, "createdAt", "id")), admin);
    }

    public DemandResponse get(Long id, User user) {
        return withCount(findVisibleOrThrow(id, user), user);
    }

    /** Validation ou rejet (ADMIN), fermeture (demandeur). */
    @Transactional
    public DemandResponse changeStatus(Long id, User user, DemandStatusRequest req) {
        PropertyDemand demand = findVisibleOrThrow(id, user);
        LocalDateTime now = LocalDateTime.now();
        DemandStatus current = demand.effectiveStatus(now);
        DemandStatus target = req.status();
        if (!DemandPolicy.allowedTransitions(current, isRequester(demand, user), isAdmin(user)).contains(target)) {
            throw new InvalidStatusTransitionException("Action impossible : demande " + current + " → " + target
                    + " non autorisée pour vous.");
        }
        switch (target) {
            case ACTIVE -> {
                demand.setPublishedAt(now);
                demand.open(demand.getDeadline(), now);
                notificationService.demandPublished(demand);
            }
            case REJECTED -> {
                String reason = trimToNull(req.reason());
                if (reason == null) {
                    throw new BadRequestException("REASON_REQUIRED", "Un motif est obligatoire pour rejeter une demande.");
                }
                demand.setStatus(target);
                demand.setRejectionReason(reason);
                demand.setRemindAt(null);
                notificationService.demandRejected(demand);
            }
            default -> {
                demand.setStatus(target);
                demand.setRemindAt(null);
            }
        }
        return withCount(demand, user);
    }

    // ------------------------------------------------------------------ tâche planifiée

    /**
     * Rappels et fermetures automatiques, toutes les 30 minutes et peu après le démarrage : un serveur qui sort
     * de veille rattrape son retard. Chaque ligne est réservée par un UPDATE conditionnel, donc deux instances
     * n'envoient pas deux fois la même notification.
     */
    @Scheduled(initialDelay = 1, fixedDelay = 30, timeUnit = TimeUnit.MINUTES)
    @Transactional
    public void processDeadlines() {
        LocalDateTime now = LocalDateTime.now();
        int reminded = 0;
        int expired = 0;
        for (PropertyDemand d : demandRepository.findByStatusAndRemindAtLessThanEqualAndExpiresAtAfter(
                DemandStatus.ACTIVE, now, now)) {
            if (demandRepository.claimReminder(d.getId(), now) > 0) {
                notificationService.demandExpiring(d);
                reminded++;
            }
        }
        for (PropertyDemand d : demandRepository.findByStatusAndExpiresAtLessThanEqual(DemandStatus.ACTIVE, now)) {
            if (demandRepository.expire(d.getId(), now) > 0) {
                notificationService.demandExpired(d);
                expired++;
            }
        }
        if (reminded + expired > 0) {
            log.info("Demandes de biens : {} rappel(s), {} terminée(s).", reminded, expired);
        }
    }

    // ------------------------------------------------------------------ utilitaires

    /** Demandeur et ADMIN : toujours. Annonceur : seulement si la demande est active. */
    PropertyDemand findVisibleOrThrow(Long id, User user) {
        return demandRepository.findWithRequesterById(id)
                .filter(d -> isRequester(d, user) || isAdmin(user) || (user.getRole().isPublisher()
                        && d.effectiveStatus(LocalDateTime.now()) == DemandStatus.ACTIVE))
                .orElseThrow(() -> new ResourceNotFoundException("Demande de bien", id));
    }

    private PageResponse<DemandResponse> toPage(Specification<PropertyDemand> spec, Pageable pageable, User viewer) {
        Page<PropertyDemand> page = demandRepository.findAll(spec, pageable);
        Map<Long, Long> counts = counts(page.map(PropertyDemand::getId).getContent(), viewer);
        return PageResponse.of(page.map(d -> toResponse(d, viewer, counts.getOrDefault(d.getId(), 0L))));
    }

    private DemandResponse withCount(PropertyDemand demand, User viewer) {
        return toResponse(demand, viewer, counts(List.of(demand.getId()), viewer).getOrDefault(demand.getId(), 0L));
    }

    private Map<Long, Long> counts(List<Long> ids, User viewer) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        boolean all = isAdmin(viewer) || viewer.getRole().isSeeker();
        List<IdCount> rows = all ? demandRepository.countProposals(ids)
                : demandRepository.countProposalsOf(ids, viewer.getId());
        return rows.stream().collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
    }

    private DemandResponse toResponse(PropertyDemand d, User viewer, long proposalCount) {
        boolean requester = isRequester(d, viewer);
        boolean admin = isAdmin(viewer);
        DemandStatus status = d.effectiveStatus(LocalDateTime.now());
        ContactSummary contact = requester || admin
                ? mapper.toContactSummary(d.getRequester(), true)
                : new ContactSummary(null, d.getRequester().getFirstName(), null, null, null);
        return new DemandResponse(d.getId(), contact, d.getTransactionType(), d.getPropertyType(), d.getCity(),
                d.getNeighborhood(), d.getMaxBudget(), d.getCurrency(), d.getMinBedrooms(), d.getDescription(),
                d.getDeadline(), status, d.getRejectionReason(), d.getPublishedAt(), d.getExpiresAt(), proposalCount,
                DemandPolicy.allowedTransitions(status, requester, admin), DemandPolicy.canExtend(status, requester),
                d.getCreatedAt(), d.getUpdatedAt());
    }

    private static boolean isRequester(PropertyDemand d, User user) {
        return d.getRequester().getId().equals(user.getId());
    }

    private static boolean isAdmin(User user) {
        return user.getRole() == Role.ADMIN;
    }

    private static Pageable sorted(Pageable pageable, Sort sort) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
