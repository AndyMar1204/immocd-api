package cd.immo.api.repository;

import cd.immo.api.entity.PropertyDemand;
import cd.immo.api.enums.DemandStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PropertyDemandRepository extends JpaRepository<PropertyDemand, Long>, JpaSpecificationExecutor<PropertyDemand> {

    @EntityGraph(attributePaths = "requester")
    Optional<PropertyDemand> findWithRequesterById(Long id);

    @Query("""
            select count(d) from PropertyDemand d where d.requester.id = :userId and (d.status = :pending
                   or (d.status = :active and d.expiresAt > :now))""")
    long countOpen(@Param("userId") Long userId, @Param("pending") DemandStatus pending,
                   @Param("active") DemandStatus active, @Param("now") LocalDateTime now);

    @EntityGraph(attributePaths = "requester")
    List<PropertyDemand> findByStatusAndExpiresAtLessThanEqual(DemandStatus status, LocalDateTime now);

    @EntityGraph(attributePaths = "requester")
    List<PropertyDemand> findByStatusAndRemindAtLessThanEqualAndExpiresAtAfter(DemandStatus status, LocalDateTime remindBefore,
                                                                              LocalDateTime now);

    /** Termine la demande ; renvoie 0 si une autre instance l'a déjà fait ou si elle vient d'être prolongée. */
    @Modifying
    @Query("""
            update PropertyDemand d set d.status = cd.immo.api.enums.DemandStatus.EXPIRED, d.remindAt = null,
                   d.updatedAt = :now, d.version = d.version + 1
            where d.id = :id and d.status = cd.immo.api.enums.DemandStatus.ACTIVE and d.expiresAt <= :now""")
    int expire(@Param("id") Long id, @Param("now") LocalDateTime now);

    /** Réserve l'envoi du rappel ; renvoie 0 s'il a déjà été envoyé. */
    @Modifying
    @Query("""
            update PropertyDemand d set d.remindAt = null, d.version = d.version + 1
            where d.id = :id and d.status = cd.immo.api.enums.DemandStatus.ACTIVE and d.remindAt <= :now""")
    int claimReminder(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Query("select p.demand.id as id, count(p) as total from DemandProposal p where p.demand.id in :ids group by p.demand.id")
    List<IdCount> countProposals(@Param("ids") Collection<Long> ids);

    @Query("""
            select p.demand.id as id, count(p) as total from DemandProposal p
            where p.demand.id in :ids and p.property.owner.id = :ownerId group by p.demand.id""")
    List<IdCount> countProposalsOf(@Param("ids") Collection<Long> ids, @Param("ownerId") Long ownerId);

    @Override
    @EntityGraph(attributePaths = "requester")
    Page<PropertyDemand> findAll(Specification<PropertyDemand> spec, Pageable pageable);
}
