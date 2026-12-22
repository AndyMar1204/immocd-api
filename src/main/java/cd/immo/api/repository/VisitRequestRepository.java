package cd.immo.api.repository;

import cd.immo.api.entity.VisitRequest;
import cd.immo.api.enums.VisitRequestStatus;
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

public interface VisitRequestRepository extends JpaRepository<VisitRequest, Long>, JpaSpecificationExecutor<VisitRequest> {

    boolean existsByPropertyIdAndRequesterIdAndStatusIn(Long propertyId, Long requesterId,
                                                         Collection<VisitRequestStatus> statuses);

    @EntityGraph(attributePaths = {"property", "property.owner", "requester"})
    Optional<VisitRequest> findWithDetailsById(Long id);

    /** Demandes en cours d'un bien (pour prévenir les demandeurs avant une annulation groupée). */
    @EntityGraph(attributePaths = {"requester"})
    List<VisitRequest> findByPropertyIdAndStatusIn(Long propertyId, Collection<VisitRequestStatus> statuses);

    /** Annule les demandes en cours d'un bien qui n'est plus disponible (vendu ou loué). */
    @Modifying
    @Query("""
            update VisitRequest v set v.status = cd.immo.api.enums.VisitRequestStatus.CANCELLED,
                   v.ownerMessage = :reason, v.updatedAt = :now, v.version = v.version + 1
            where v.property.id = :propertyId and v.status in :statuses""")
    int cancelActiveForProperty(@Param("propertyId") Long propertyId,
                                @Param("statuses") Collection<VisitRequestStatus> statuses,
                                @Param("reason") String reason,
                                @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from VisitRequest v where v.requester.id = :userId")
    int deleteByRequesterId(@Param("userId") Long userId);

    @Modifying
    @Query("delete from VisitRequest v where v.property.id in :propertyIds")
    int deleteByPropertyIdIn(@Param("propertyIds") Collection<Long> propertyIds);

    @Override
    @EntityGraph(attributePaths = {"property", "property.owner", "requester"})
    Page<VisitRequest> findAll(Specification<VisitRequest> spec, Pageable pageable);
}
