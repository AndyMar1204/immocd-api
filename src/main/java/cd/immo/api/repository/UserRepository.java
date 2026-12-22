package cd.immo.api.repository;

import cd.immo.api.entity.User;
import cd.immo.api.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByGoogleId(String googleId);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    List<User> findByRoleAndEnabledTrue(Role role);

    /** Annonceurs actifs ayant au moins une annonce dans cette ville. */
    @Query("""
            select u from User u where u.enabled = true and u.role in :roles and exists (
                select p.id from Property p where p.owner = u and lower(p.address.city) = lower(:city))""")
    List<User> findPublishersWithListingIn(@Param("city") String city, @Param("roles") Collection<Role> roles);
}
