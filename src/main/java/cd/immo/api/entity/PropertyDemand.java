package cd.immo.api.entity;

import cd.immo.api.enums.CurrencyCode;
import cd.immo.api.enums.DemandDeadline;
import cd.immo.api.enums.DemandStatus;
import cd.immo.api.enums.PropertyType;
import cd.immo.api.enums.TransactionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Bien recherché par un locataire ou un acheteur qui ne l'a pas trouvé dans les annonces. */
@Entity
@Table(name = "property_demands", indexes = {
        @Index(name = "idx_demand_status_expires", columnList = "status, expires_at"),
        @Index(name = "idx_demand_requester", columnList = "requester_id, created_at"),
        @Index(name = "idx_demand_city", columnList = "city")
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PropertyDemand {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false, foreignKey = @ForeignKey(name = "fk_demand_requester"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User requester;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "transaction_type", nullable = false, length = 10)
    private TransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "property_type", nullable = false, length = 20)
    private PropertyType propertyType;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(length = 100)
    private String neighborhood;

    @Column(name = "max_budget", nullable = false, precision = 15, scale = 2)
    private BigDecimal maxBudget;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 3)
    private CurrencyCode currency;

    @Column(name = "min_bedrooms")
    private Integer minBedrooms;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private DemandDeadline deadline;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private DemandStatus status = DemandStatus.PENDING;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    /** Date de validation par un administrateur. */
    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    /** Fin du délai, fixée à la validation ou à la prolongation. */
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    /** Date du rappel de fin de délai ; null si aucun rappel n'est à envoyer. */
    @Column(name = "remind_at")
    private LocalDateTime remindAt;

    @Version
    private Long version;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Statut réel : une demande dont le délai est dépassé est terminée, même si la tâche planifiée
     * n'est pas encore passée (serveur en veille).
     */
    public DemandStatus effectiveStatus(LocalDateTime now) {
        return status == DemandStatus.ACTIVE && expiresAt != null && !expiresAt.isAfter(now)
                ? DemandStatus.EXPIRED : status;
    }

    /** Ouvre la demande aux annonceurs pour la durée choisie, à partir de maintenant. */
    public void open(DemandDeadline chosen, LocalDateTime now) {
        deadline = chosen;
        expiresAt = chosen.expiresFrom(now);
        remindAt = chosen.reminderFor(expiresAt);
        status = DemandStatus.ACTIVE;
    }
}
