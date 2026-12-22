package cd.immo.api.service;

import cd.immo.api.dto.NotificationResponse;
import cd.immo.api.dto.PageResponse;
import cd.immo.api.dto.UnreadCountResponse;
import cd.immo.api.entity.DemandProposal;
import cd.immo.api.entity.Notification;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.PropertyDemand;
import cd.immo.api.entity.User;
import cd.immo.api.entity.VisitRequest;
import cd.immo.api.enums.NotificationType;
import cd.immo.api.enums.ProposalStatus;
import cd.immo.api.enums.Role;
import cd.immo.api.enums.TransactionType;
import cd.immo.api.exception.ResourceNotFoundException;
import cd.immo.api.push.PushService;
import cd.immo.api.repository.NotificationRepository;
import cd.immo.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Notifications de l'application (cloche). Les méthodes « événement » sont appelées par les services métier
 * dans leur propre transaction : la notification n'existe que si l'action est validée.
 * <p>
 * Chaque notification enregistrée est aussi envoyée en push (Firebase) après validation de la transaction.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class NotificationService {

    /** Les notifications lues sont supprimées après ce délai. */
    static final int RETENTION_DAYS = 90;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH'h'mm", Locale.FRENCH);

    static final String OWNER_VISITS = "/proprietaire/visites";
    static final String SEEKER_VISITS = "/mon-espace/visites";
    static final String SAVED_SEARCHES = "/mon-espace/alertes";
    static final String MODERATION = "/admin/moderation";
    static final String DEMAND_MODERATION = "/admin/demandes";
    static final String SEEKER_DEMANDS = "/mon-espace/demandes";
    static final String PUBLISHER_DEMANDS = "/proprietaire/demandes";
    static final String DISCUSSIONS = "/discussions/";

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH);
    private static final Set<Role> DEMAND_AUDIENCE = EnumSet.of(Role.AGENCY_OWNER, Role.AGENT, Role.PROPERTY_OWNER);

    private final NotificationRepository repository;
    private final UserRepository userRepository;
    private final PushService pushService;

    // ------------------------------------------------------------------ lecture (utilisateur connecté)

    public PageResponse<NotificationResponse> list(User user, boolean unreadOnly, Pageable pageable) {
        var page = unreadOnly
                ? repository.findByRecipientIdAndReadAtIsNull(user.getId(), pageable)
                : repository.findByRecipientId(user.getId(), pageable);
        return PageResponse.of(page.map(NotificationService::toResponse));
    }

    public UnreadCountResponse unreadCount(User user) {
        return new UnreadCountResponse(repository.countByRecipientIdAndReadAtIsNull(user.getId()));
    }

    @Transactional
    public NotificationResponse markRead(User user, Long id) {
        Notification n = findOwned(user, id);
        if (n.getReadAt() == null) {
            n.setReadAt(LocalDateTime.now());
        }
        return toResponse(n);
    }

    @Transactional
    public void markAllRead(User user) {
        repository.markAllRead(user.getId(), LocalDateTime.now());
    }

    @Transactional
    public void delete(User user, Long id) {
        repository.delete(findOwned(user, id));
    }

    // ------------------------------------------------------------------ événements : visites

    /** Nouvelle demande de visite : prévient le propriétaire de l'annonce. */
    @Transactional
    public void visitRequested(VisitRequest v) {
        Property p = v.getProperty();
        notify(p.getOwner(), NotificationType.VISIT_REQUESTED,
                "Nouvelle demande de visite",
                fullName(v.getRequester()) + " souhaite visiter « " + p.getTitle() + " » le "
                        + format(v.getPreferredAt()) + ".",
                OWNER_VISITS, p.getId());
    }

    /** Changement de statut d'une visite : prévient l'autre partie que celle qui a agi. */
    @Transactional
    public void visitStatusChanged(VisitRequest v, User actor) {
        Property p = v.getProperty();
        User requester = v.getRequester();
        User owner = p.getOwner();
        String title = "« " + p.getTitle() + " »";
        switch (v.getStatus()) {
            case ACCEPTED -> notify(requester, NotificationType.VISIT_ACCEPTED,
                    "Visite acceptée",
                    "Votre visite de " + title + " est confirmée pour le " + format(v.getConfirmedAt()) + "."
                            + suffix(v.getOwnerMessage()),
                    SEEKER_VISITS, p.getId());
            case DECLINED -> notify(requester, NotificationType.VISIT_DECLINED,
                    "Visite refusée",
                    "Votre demande de visite de " + title + " a été refusée." + suffix(v.getOwnerMessage()),
                    SEEKER_VISITS, p.getId());
            case COMPLETED -> notify(requester, NotificationType.VISIT_COMPLETED,
                    "Visite effectuée",
                    "Votre visite de " + title + " est marquée comme effectuée.",
                    SEEKER_VISITS, p.getId());
            case CANCELLED -> {
                if (actor.getId().equals(requester.getId())) {
                    notify(owner, NotificationType.VISIT_CANCELLED,
                            "Visite annulée",
                            fullName(requester) + " a annulé sa visite de " + title + ".",
                            OWNER_VISITS, p.getId());
                } else {
                    notify(requester, NotificationType.VISIT_CANCELLED,
                            "Visite annulée",
                            "Votre visite de " + title + " a été annulée par le propriétaire."
                                    + suffix(v.getOwnerMessage()),
                            SEEKER_VISITS, p.getId());
                }
            }
            default -> {
                // PENDING : pas de notification (création traitée par visitRequested)
            }
        }
    }

    /** Visites annulées automatiquement parce que le bien est vendu ou loué. */
    @Transactional
    public void visitsCancelledByAvailability(Property p, Collection<VisitRequest> cancelled) {
        String reason = p.getTransactionType() == TransactionType.SALE ? "vendu" : "loué";
        for (VisitRequest v : cancelled) {
            notify(v.getRequester(), NotificationType.VISIT_CANCELLED,
                    "Visite annulée",
                    "« " + p.getTitle() + " » a été " + reason + " : votre demande de visite est annulée.",
                    SEEKER_VISITS, p.getId());
        }
    }

    // ------------------------------------------------------------------ événements : annonces

    /** Annonce validée par un administrateur. */
    @Transactional
    public void propertyPublished(Property p, User actor) {
        if (p.getOwner().getId().equals(actor.getId())) {
            return;
        }
        notify(p.getOwner(), NotificationType.PROPERTY_PUBLISHED,
                "Annonce publiée",
                "Votre annonce « " + p.getTitle() + " » a été validée et est maintenant en ligne.",
                "/annonces/" + p.getId(), p.getId());
    }

    /** Annonce rejetée par un administrateur. */
    @Transactional
    public void propertyRejected(Property p, User actor) {
        if (p.getOwner().getId().equals(actor.getId())) {
            return;
        }
        notify(p.getOwner(), NotificationType.PROPERTY_REJECTED,
                "Annonce rejetée",
                "Votre annonce « " + p.getTitle() + " » a été rejetée." + suffix(p.getRejectionReason())
                        + " Corrigez-la pour la soumettre à nouveau.",
                "/proprietaire/annonces/" + p.getId(), p.getId());
    }

    /** Annonce en attente de modération : prévient tous les administrateurs actifs. */
    @Transactional
    public void propertyPendingReview(Property p) {
        for (User admin : userRepository.findByRoleAndEnabledTrue(Role.ADMIN)) {
            notify(admin, NotificationType.PROPERTY_PENDING_REVIEW,
                    "Annonce à modérer",
                    "« " + p.getTitle() + " » de " + fullName(p.getOwner()) + " attend votre validation.",
                    MODERATION, p.getId());
        }
    }

    /** Nouvelle annonce correspondant à une recherche enregistrée. */
    @Transactional
    public void savedSearchMatch(User seeker, String searchName, Property p) {
        notify(seeker, NotificationType.SAVED_SEARCH_MATCH,
                "Nouvelle annonce pour « " + searchName + " »",
                "« " + p.getTitle() + " » correspond à votre recherche enregistrée.",
                "/annonces/" + p.getId(), p.getId());
    }

    // ------------------------------------------------------------------ événements : demandes de biens

    /** Demande en attente de validation : prévient tous les administrateurs actifs. */
    @Transactional
    public void demandPendingReview(PropertyDemand d) {
        for (User admin : userRepository.findByRoleAndEnabledTrue(Role.ADMIN)) {
            notify(admin, NotificationType.DEMAND_PENDING_REVIEW,
                    "Demande de bien à valider",
                    fullName(d.getRequester()) + " recherche : " + describe(d) + ".",
                    DEMAND_MODERATION, null);
        }
    }

    /** Demande validée : prévient le demandeur, et les annonceurs qui ont une annonce dans la ville. */
    @Transactional
    public void demandPublished(PropertyDemand d) {
        notify(d.getRequester(), NotificationType.DEMAND_PUBLISHED,
                "Demande publiée",
                "Votre demande (" + describe(d) + ") est visible par les agences et les propriétaires jusqu'au "
                        + DAY.format(d.getExpiresAt()) + ".",
                demandLink(d), null);
        for (User publisher : userRepository.findPublishersWithListingIn(d.getCity(), DEMAND_AUDIENCE)) {
            notify(publisher, NotificationType.DEMAND_MATCH,
                    "Un bien est recherché à " + d.getCity(),
                    "Demande : " + describe(d) + ". Proposez une de vos annonces.",
                    PUBLISHER_DEMANDS, null);
        }
    }

    @Transactional
    public void demandRejected(PropertyDemand d) {
        notify(d.getRequester(), NotificationType.DEMAND_REJECTED,
                "Demande rejetée",
                "Votre demande (" + describe(d) + ") a été rejetée." + suffix(d.getRejectionReason()),
                demandLink(d), null);
    }

    @Transactional
    public void demandExpiring(PropertyDemand d) {
        notify(d.getRequester(), NotificationType.DEMAND_EXPIRING,
                "Votre demande se termine bientôt",
                "Votre demande (" + describe(d) + ") se ferme le " + DAY.format(d.getExpiresAt())
                        + ". Prolongez-la si vous cherchez encore.",
                demandLink(d), null);
    }

    @Transactional
    public void demandExpired(PropertyDemand d) {
        notify(d.getRequester(), NotificationType.DEMAND_EXPIRED,
                "Votre demande est terminée",
                "Le délai de votre demande (" + describe(d) + ") est dépassé. Vous pouvez la prolonger.",
                demandLink(d), null);
    }

    @Transactional
    public void proposalReceived(DemandProposal p) {
        notify(p.requester(), NotificationType.PROPOSAL_RECEIVED,
                "Un bien vous est proposé",
                fullName(p.publisher()) + " vous propose « " + p.getProperty().getTitle() + " ».",
                DISCUSSIONS + p.getId(), p.getProperty().getId());
    }

    @Transactional
    public void proposalAnswered(DemandProposal p) {
        boolean accepted = p.getStatus() == ProposalStatus.ACCEPTED;
        String title = "« " + p.getProperty().getTitle() + " »";
        notify(p.publisher(), accepted ? NotificationType.PROPOSAL_ACCEPTED : NotificationType.PROPOSAL_DECLINED,
                accepted ? "Contact accepté" : "Proposition refusée",
                accepted
                        ? fullName(p.requester()) + " est intéressé par " + title + " et partage son numéro."
                        : "Votre proposition " + title + " n'a pas été retenue.",
                DISCUSSIONS + p.getId(), p.getProperty().getId());
    }

    /** Nouveau message : une seule notification par discussion tant que la précédente n'est pas lue. */
    @Transactional
    public void proposalMessage(DemandProposal p, User sender, String text) {
        User recipient = p.isRequester(sender) ? p.publisher() : p.requester();
        String link = DISCUSSIONS + p.getId();
        if (repository.existsByRecipientIdAndTypeAndLinkAndReadAtIsNull(
                recipient.getId(), NotificationType.PROPOSAL_MESSAGE, link)) {
            return;
        }
        // Avant l'accord du demandeur, l'annonceur ne connaît que son prénom.
        String name = p.isRequester(sender) && p.getStatus() != ProposalStatus.ACCEPTED
                ? p.requester().getFirstName() : fullName(p.isRequester(sender) ? p.requester() : p.publisher());
        notify(recipient, NotificationType.PROPOSAL_MESSAGE, "Message de " + name, truncate(text, 200),
                link, p.getProperty().getId());
    }

    /** L'utilisateur vient de lire cette discussion : ses notifications n'ont plus à rester non lues. */
    @Transactional
    public void discussionRead(User user, Long proposalId) {
        repository.markLinkRead(user.getId(), DISCUSSIONS + proposalId, LocalDateTime.now());
    }

    // ------------------------------------------------------------------ maintenance

    /** Purge quotidienne (3 h) des notifications lues depuis plus de 90 jours. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeOldNotifications() {
        int deleted = repository.deleteReadBefore(LocalDateTime.now().minusDays(RETENTION_DAYS));
        if (deleted > 0) {
            log.info("{} notifications lues supprimées (plus de {} jours).", deleted, RETENTION_DAYS);
        }
    }

    // ------------------------------------------------------------------ utilitaires

    /** Seul point de création d'une notification : enregistrement puis push. */
    void notify(User recipient, NotificationType type, String title, String body, String link, Long propertyId) {
        if (recipient == null || recipient.getId() == null) {
            return;
        }
        Notification saved = repository.save(Notification.builder()
                .recipient(userRepository.getReferenceById(recipient.getId()))
                .type(type)
                .title(truncate(title, 150))
                .body(truncate(body, 500))
                .link(link)
                .propertyId(propertyId)
                .build());
        pushService.sendAfterCommit(recipient.getId(), saved);
    }

    private Notification findOwned(User user, Long id) {
        return repository.findByIdAndRecipientId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", id));
    }

    static NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
                n.getPropertyId(), n.getReadAt() != null, n.getReadAt(), n.getCreatedAt());
    }

    private static String demandLink(PropertyDemand d) {
        return SEEKER_DEMANDS + "/" + d.getId();
    }

    /** Ex. « maison à louer, Bukavu (Ibanda) ». */
    private static String describe(PropertyDemand d) {
        return d.getPropertyType().name().toLowerCase(Locale.ROOT).replace("entrepot", "entrepôt")
                + (d.getTransactionType() == TransactionType.RENT ? " à louer, " : " à acheter, ")
                + d.getCity() + (d.getNeighborhood() == null ? "" : " (" + d.getNeighborhood() + ")");
    }

    private static String fullName(User u) {
        return (u.getFirstName() + " " + u.getLastName()).trim();
    }

    private static String format(LocalDateTime date) {
        return date == null ? "" : DATE.format(date);
    }

    private static String suffix(String message) {
        return message == null || message.isBlank() ? "" : " Message : « " + message.trim() + " »";
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
