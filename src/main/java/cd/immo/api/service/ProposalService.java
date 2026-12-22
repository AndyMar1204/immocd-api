package cd.immo.api.service;

import cd.immo.api.dto.*;
import cd.immo.api.entity.DemandProposal;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.PropertyDemand;
import cd.immo.api.entity.ProposalMessage;
import cd.immo.api.entity.User;
import cd.immo.api.enums.DemandStatus;
import cd.immo.api.enums.PropertyStatus;
import cd.immo.api.enums.ProposalStatus;
import cd.immo.api.enums.TransactionType;
import cd.immo.api.exception.*;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Annonces proposées en réponse à une demande, et discussion entre le demandeur et l'annonceur.
 * Seules ces deux personnes y ont accès (404 pour toutes les autres, administrateurs compris).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProposalService {

    /** Évite qu'un annonceur propose tout son catalogue à la même personne. */
    static final int MAX_PER_PUBLISHER = 3;
    private static final int MESSAGES_PER_LOAD = 200;

    private final DemandService demandService;
    private final DemandProposalRepository proposalRepository;
    private final ProposalMessageRepository messageRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final EntityMapper mapper;
    private final NotificationService notificationService;

    // ------------------------------------------------------------------ propositions

    @Transactional
    public ProposalResponse create(Long demandId, User user, ProposalCreateRequest req) {
        PropertyDemand demand = demandService.findVisibleOrThrow(demandId, user);
        if (demand.effectiveStatus(LocalDateTime.now()) != DemandStatus.ACTIVE) {
            throw new ConflictException("DEMAND_NOT_ACTIVE", "Cette demande n'est plus ouverte.");
        }
        if (demand.getRequester().getId().equals(user.getId())) {
            throw new ForbiddenOperationException("Vous ne pouvez pas répondre à votre propre demande.");
        }
        Property property = propertyRepository.findWithOwnerById(req.propertyId())
                .filter(p -> p.getOwner().getId().equals(user.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Annonce", req.propertyId()));
        if (property.getStatus() != PropertyStatus.PUBLISHED) {
            throw new ConflictException("PROPERTY_NOT_AVAILABLE", "Seule une annonce publiée et disponible peut être proposée.");
        }
        if (property.getTransactionType() != demand.getTransactionType()) {
            throw new BadRequestException("TRANSACTION_MISMATCH", demand.getTransactionType() == TransactionType.RENT
                    ? "Cette personne cherche une location : proposez un bien à louer."
                    : "Cette personne cherche à acheter : proposez un bien à vendre.");
        }
        if (proposalRepository.existsByDemandIdAndPropertyId(demandId, property.getId())) {
            throw new ConflictException("ALREADY_PROPOSED", "Vous avez déjà proposé cette annonce pour cette demande.");
        }
        if (proposalRepository.countByDemandIdAndPropertyOwnerId(demandId, user.getId()) >= MAX_PER_PUBLISHER) {
            throw new ConflictException("PROPOSAL_LIMIT",
                    "Vous pouvez proposer " + MAX_PER_PUBLISHER + " annonces au maximum pour une même demande.");
        }
        DemandProposal proposal = proposalRepository.save(DemandProposal.builder()
                .demand(demand)
                .property(property)
                .lastMessageAt(Instant.now())
                .build());
        if (req.message() != null && !req.message().isBlank()) {
            messageRepository.save(message(proposal, user, req.message()));
        }
        notificationService.proposalReceived(proposal);
        return toResponse(proposal, user, 0);
    }

    /** Mes discussions : propositions reçues (demandeur) ou faites (annonceur), les plus récentes d'abord. */
    public PageResponse<ProposalResponse> findMine(User user, Long demandId, Pageable pageable) {
        Specification<DemandProposal> spec = (root, query, cb) -> cb.or(
                cb.equal(root.get("demand").get("requester").get("id"), user.getId()),
                cb.equal(root.get("property").get("owner").get("id"), user.getId()));
        if (demandId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("demand").get("id"), demandId));
        }
        Page<DemandProposal> page = proposalRepository.findAll(spec, PageRequest.of(pageable.getPageNumber(),
                pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "lastMessageAt", "id")));
        Map<Long, Long> unread = unread(page.map(DemandProposal::getId).getContent(), user);
        return PageResponse.of(page.map(p -> toResponse(p, user, unread.getOrDefault(p.getId(), 0L))));
    }

    public ProposalResponse get(Long id, User user) {
        DemandProposal proposal = findMineOrThrow(id, user);
        return toResponse(proposal, user, unread(List.of(id), user).getOrDefault(id, 0L));
    }

    /** Réponse du demandeur. Accepter partage les numéros des deux personnes ; refuser ferme la discussion. */
    @Transactional
    public ProposalResponse answer(Long id, User user, ProposalStatus target) {
        DemandProposal proposal = findMineOrThrow(id, user);
        if (!DemandPolicy.allowedAnswers(proposal.getStatus(), proposal.isRequester(user)).contains(target)) {
            throw new InvalidStatusTransitionException("Action impossible : proposition " + proposal.getStatus()
                    + " → " + target + " non autorisée pour vous.");
        }
        proposal.setStatus(target);
        notificationService.proposalAnswered(proposal);
        return toResponse(proposal, user, 0);
    }

    // ------------------------------------------------------------------ messages

    /**
     * @param afterId identifiant du dernier message déjà affiché ; null au premier chargement (derniers messages)
     */
    @Transactional
    public List<MessageResponse> messages(Long id, User user, Long afterId) {
        DemandProposal proposal = findMineOrThrow(id, user);
        List<ProposalMessage> messages;
        if (afterId == null) {
            messages = new ArrayList<>(messageRepository.findByProposalIdOrderByIdDesc(id, Limit.of(MESSAGES_PER_LOAD)));
            Collections.reverse(messages);
        } else {
            messages = messageRepository.findByProposalIdAndIdGreaterThanOrderByIdAsc(id, afterId, Limit.of(MESSAGES_PER_LOAD));
        }
        // Convertis avant les UPDATE : rien n'est relu ensuite.
        List<MessageResponse> response = messages.stream().map(m -> toMessage(m, user)).toList();
        if (!messages.isEmpty()) {
            Instant readUntil = messages.get(messages.size() - 1).getCreatedAt();
            if (proposal.isRequester(user)) {
                proposalRepository.markReadByRequester(id, readUntil);
            } else {
                proposalRepository.markReadByPublisher(id, readUntil);
            }
        }
        if (afterId == null || !messages.isEmpty()) {
            notificationService.discussionRead(user, id);
        }
        return response;
    }

    @Transactional
    public MessageResponse send(Long id, User user, String body) {
        DemandProposal proposal = findMineOrThrow(id, user);
        if (!canWrite(proposal, user)) {
            throw new ConflictException("DISCUSSION_CLOSED", proposal.getStatus() == ProposalStatus.DECLINED
                    ? "Cette discussion est fermée."
                    : "Attendez la réponse du demandeur avant d'écrire un autre message.");
        }
        ProposalMessage message = messageRepository.save(message(proposal, user, body));
        proposalRepository.touch(id, message.getCreatedAt());
        notificationService.proposalMessage(proposal, user, message.getBody());
        return toMessage(message, user);
    }

    // ------------------------------------------------------------------ utilitaires

    private DemandProposal findMineOrThrow(Long id, User user) {
        return proposalRepository.findWithDetailsById(id)
                .filter(p -> p.isRequester(user) || p.isPublisher(user))
                .orElseThrow(() -> new ResourceNotFoundException("Discussion", id));
    }

    private ProposalMessage message(DemandProposal proposal, User sender, String body) {
        return ProposalMessage.builder()
                .proposal(proposal)
                .sender(userRepository.getReferenceById(sender.getId()))
                .body(body.trim())
                .build();
    }

    private boolean canWrite(DemandProposal p, User user) {
        boolean requesterHasWritten = p.getStatus() == ProposalStatus.PROPOSED && !p.isRequester(user)
                && messageRepository.existsByProposalIdAndSenderId(p.getId(), p.requester().getId());
        return DemandPolicy.canWrite(p.getStatus(), p.isRequester(user), requesterHasWritten);
    }

    private Map<Long, Long> unread(List<Long> ids, User user) {
        return ids.isEmpty() ? Map.of() : messageRepository.countUnread(ids, user.getId()).stream()
                .collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
    }

    private ProposalResponse toResponse(DemandProposal p, User viewer, long unreadCount) {
        PropertyDemand d = p.getDemand();
        boolean requesterSide = p.isRequester(viewer);
        boolean accepted = p.getStatus() == ProposalStatus.ACCEPTED;
        return new ProposalResponse(
                p.getId(),
                new ProposalResponse.DemandInfo(d.getId(), d.getTransactionType(), d.getPropertyType(), d.getCity(),
                        d.getNeighborhood(), d.getMaxBudget(), d.getCurrency(), d.effectiveStatus(LocalDateTime.now())),
                mapper.toPropertySummary(p.getProperty()),
                contact(requesterSide ? p.publisher() : p.requester(), requesterSide || accepted, accepted),
                requesterSide,
                p.getStatus(),
                canWrite(p, viewer),
                DemandPolicy.allowedAnswers(p.getStatus(), requesterSide),
                unreadCount,
                p.getLastMessageAt(),
                p.getCreatedAt());
    }

    /** L'e-mail n'est jamais partagé : seul le numéro l'est, après accord. */
    private static ContactSummary contact(User u, boolean withFullName, boolean withPhone) {
        return new ContactSummary(withFullName ? u.getId() : null,
                withFullName ? (u.getFirstName() + " " + u.getLastName()).trim() : u.getFirstName(),
                withPhone ? u.getPhone() : null, null, withFullName ? u.getProfilePhotoUrl() : null);
    }

    private static MessageResponse toMessage(ProposalMessage m, User viewer) {
        return new MessageResponse(m.getId(), m.getSender().getId().equals(viewer.getId()), m.getBody(), m.getCreatedAt());
    }
}
