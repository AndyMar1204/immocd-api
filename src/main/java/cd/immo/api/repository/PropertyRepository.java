package cd.immo.api.repository;

import cd.immo.api.entity.Property;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.List;

public interface PropertyRepository extends JpaRepository<Property, Long>, JpaSpecificationExecutor<Property> {

    @EntityGraph(attributePaths = "owner")
    Optional<Property> findWithOwnerById(Long id);

    @EntityGraph(attributePaths = "photos")
    List<Property> findByOwnerId(Long ownerId);

    /** Charge le propriétaire en même temps que les annonces (évite le problème N+1). */
    @Override
    @EntityGraph(attributePaths = "owner")
    Page<Property> findAll(Specification<Property> spec, Pageable pageable);
}
