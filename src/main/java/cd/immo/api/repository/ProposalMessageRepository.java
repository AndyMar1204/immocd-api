package cd.immo.api.repository;

import cd.immo.api.entity.ProposalMessage;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProposalMessageRepository extends JpaRepository<ProposalMessage, Long> {

    List<ProposalMessage> findByProposalIdAndIdGreaterThanOrderByIdAsc(Long proposalId, Long afterId, Limit limit);

    List<ProposalMessage> findByProposalIdOrderByIdDesc(Long proposalId, Limit limit);

    boolean existsByProposalIdAndSenderId(Long proposalId, Long senderId);

    /** Messages de l'autre personne, arrivés depuis ma dernière lecture. */
    @Query("""
            select m.proposal.id as id, count(m) as total from ProposalMessage m
            where m.proposal.id in :ids and m.sender.id <> :userId
              and ((m.proposal.demand.requester.id = :userId
                    and (m.proposal.requesterReadAt is null or m.createdAt > m.proposal.requesterReadAt))
                or (m.proposal.demand.requester.id <> :userId
                    and (m.proposal.publisherReadAt is null or m.createdAt > m.proposal.publisherReadAt)))
            group by m.proposal.id""")
    List<IdCount> countUnread(@Param("ids") Collection<Long> ids, @Param("userId") Long userId);
}
