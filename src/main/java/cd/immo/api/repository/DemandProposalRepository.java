package cd.immo.api.repository;

import cd.immo.api.entity.DemandProposal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface DemandProposalRepository extends JpaRepository<DemandProposal, Long>, JpaSpecificationExecutor<DemandProposal> {

    @EntityGraph(attributePaths = {"demand", "demand.requester", "property", "property.owner"})
    Optional<DemandProposal> findWithDetailsById(Long id);

    boolean existsByDemandIdAndPropertyId(Long demandId, Long propertyId);

    long countByDemandIdAndPropertyOwnerId(Long demandId, Long ownerId);

    @Modifying
    @Query("update DemandProposal p set p.requesterReadAt = :at where p.id = :id and (p.requesterReadAt is null or p.requesterReadAt < :at)")
    int markReadByRequester(@Param("id") Long id, @Param("at") Instant at);

    @Modifying
    @Query("update DemandProposal p set p.publisherReadAt = :at where p.id = :id and (p.publisherReadAt is null or p.publisherReadAt < :at)")
    int markReadByPublisher(@Param("id") Long id, @Param("at") Instant at);

    @Modifying
    @Query("update DemandProposal p set p.lastMessageAt = :at where p.id = :id")
    int touch(@Param("id") Long id, @Param("at") Instant at);

    @Override
    @EntityGraph(attributePaths = {"demand", "demand.requester", "property", "property.owner"})
    Page<DemandProposal> findAll(Specification<DemandProposal> spec, Pageable pageable);
}
