package cd.immo.api.repository;

import cd.immo.api.entity.SavedSearch;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SavedSearchRepository extends JpaRepository<SavedSearch, Long> {

    @Modifying
    @Query("delete from SavedSearch s where s.user.id = :userId")
    int deleteByUserId(@Param("userId") Long userId);

    List<SavedSearch> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<SavedSearch> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    /** Toutes les recherches enregistrées, avec leur utilisateur (alertes de nouvelles annonces). */
    @EntityGraph(attributePaths = {"user"})
    @Query("select s from SavedSearch s where s.user.enabled = true")
    List<SavedSearch> findAllActiveWithUser();
}
