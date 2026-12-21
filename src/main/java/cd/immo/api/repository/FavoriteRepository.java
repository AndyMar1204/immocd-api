package cd.immo.api.repository;

import cd.immo.api.entity.Favorite;
import cd.immo.api.enums.PropertyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    boolean existsByUserIdAndPropertyId(Long userId, Long propertyId);

    @Modifying
    @Query("delete from Favorite f where f.user.id = :userId and f.property.id = :propertyId")
    int deleteByUserAndProperty(@Param("userId") Long userId, @Param("propertyId") Long propertyId);

    @Modifying
    @Query("delete from Favorite f where f.user.id = :userId")
    int deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("delete from Favorite f where f.property.id in :propertyIds")
    int deleteByPropertyIdIn(@Param("propertyIds") Collection<Long> propertyIds);

    /** Favoris dont l'annonce est encore visible du public, avec l'annonce et son propriétaire (pas de N+1). */
    @EntityGraph(attributePaths = {"property", "property.owner"})
    Page<Favorite> findByUserIdAndPropertyStatusIn(Long userId, Collection<PropertyStatus> statuses, Pageable pageable);

    @Query("select f.property.id from Favorite f where f.user.id = :userId")
    List<Long> findPropertyIdsByUserId(@Param("userId") Long userId);
}
