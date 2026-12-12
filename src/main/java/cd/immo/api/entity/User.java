package cd.immo.api.entity;

import cd.immo.api.enums.Role;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Utilisateur de la plateforme. Implémente {@link UserDetails} afin d'être utilisé
 * directement comme principal Spring Security.
 */
@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"))
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(nullable = false)
    private String password;

    /** Stocké en VARCHAR (et non en ENUM MySQL) pour pouvoir ajouter un rôle sans migration de colonne. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private Role role;

    /** URL relative de la photo de profil (ex. /files/profiles/user-1-xxx.jpg). */
    @Column(name = "profile_photo_url", length = 500)
    private String profilePhotoUrl;

    @Builder.Default
    @Column(nullable = false)
    private boolean enabled = true;

    /**
     * Version des jetons : incrémentée au changement de mot de passe ou à la désactivation du compte,
     * elle invalide immédiatement tous les jetons d'accès déjà émis (claim « ver »).
     */
    @Builder.Default
    @Column(name = "token_version", nullable = false, columnDefinition = "int not null default 0")
    private int tokenVersion = 0;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getUsername() {
        return email;
    }

    /** Invalide tous les jetons d'accès émis jusqu'ici pour cet utilisateur. */
    public void revokeIssuedTokens() {
        this.tokenVersion++;
    }
}
