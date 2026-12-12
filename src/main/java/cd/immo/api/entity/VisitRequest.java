package cd.immo.api.entity;

import cd.immo.api.enums.VisitRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * Demande de visite d'un bien, faite par un locataire (location) ou un acheteur (vente)
 * et traitée par le propriétaire de l'annonce.
 */
@Entity
@Table(name = "visit_requests", indexes = {
        @Index(name = "idx_visit_property_status", columnList = "property_id, status"),
        @Index(name = "idx_visit_requester_status", columnList = "requester_id, status")
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false, foreignKey = @ForeignKey(name = "fk_visit_property"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Property property;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false, foreignKey = @ForeignKey(name = "fk_visit_requester"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User requester;

    /** Date et heure souhaitées par le demandeur (heure locale du bien). */
    @Column(name = "preferred_at", nullable = false)
    private LocalDateTime preferredAt;

    /** Date et heure retenues par le propriétaire à l'acceptation (par défaut : la date souhaitée). */
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(length = 1000)
    private String message;

    /** Réponse du propriétaire (motif de refus, consignes d'accès…). */
    @Column(name = "owner_message", length = 500)
    private String ownerMessage;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private VisitRequestStatus status = VisitRequestStatus.PENDING;

    /** Verrou optimiste : deux réponses simultanées ne s'écrasent pas (409 CONCURRENT_MODIFICATION). */
    @Version
    private Long version;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
