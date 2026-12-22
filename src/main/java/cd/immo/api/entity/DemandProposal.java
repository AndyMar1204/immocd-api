package cd.immo.api.entity;

import cd.immo.api.enums.ProposalStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.time.LocalDateTime;

/** Annonce proposée en réponse à une demande de bien. Elle porte la discussion entre les deux personnes. */
@Entity
@Table(name = "demand_proposals",
        uniqueConstraints = @UniqueConstraint(name = "uk_proposal_demand_property", columnNames = {"demand_id", "property_id"}),
        indexes = {
                @Index(name = "idx_proposal_property", columnList = "property_id"),
                @Index(name = "idx_proposal_last_message", columnList = "last_message_at")
        })
@DynamicUpdate // un changement de statut ne doit pas écraser une lecture ou un message arrivés en même temps
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemandProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "demand_id", nullable = false, foreignKey = @ForeignKey(name = "fk_proposal_demand"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private PropertyDemand demand;

    /** L'annonceur est le propriétaire de cette annonce. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false, foreignKey = @ForeignKey(name = "fk_proposal_property"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Property property;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ProposalStatus status = ProposalStatus.PROPOSED;

    /** Date du dernier message (ou de la proposition) : tri des discussions. */
    @Column(name = "last_message_at", nullable = false)
    private Instant lastMessageAt;

    /** Date du dernier message lu par le demandeur. */
    @Column(name = "requester_read_at")
    private Instant requesterReadAt;

    /** Date du dernier message lu par l'annonceur. */
    @Column(name = "publisher_read_at")
    private Instant publisherReadAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public User requester() {
        return demand.getRequester();
    }

    public User publisher() {
        return property.getOwner();
    }

    public boolean isRequester(User user) {
        return requester().getId().equals(user.getId());
    }

    public boolean isPublisher(User user) {
        return publisher().getId().equals(user.getId());
    }
}
