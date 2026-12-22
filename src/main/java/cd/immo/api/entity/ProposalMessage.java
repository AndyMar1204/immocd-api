package cd.immo.api.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/** Message d'une discussion. Jamais modifié après l'envoi : pas de date de modification. */
@Entity
@Table(name = "proposal_messages", indexes = @Index(name = "idx_message_proposal", columnList = "proposal_id, id"))
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProposalMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proposal_id", nullable = false, foreignKey = @ForeignKey(name = "fk_message_proposal"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private DemandProposal proposal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false, foreignKey = @ForeignKey(name = "fk_message_sender"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User sender;

    @Column(nullable = false, length = 2000)
    private String body;

    /** Instant (et non LocalDateTime) : l'heure affichée doit être juste quel que soit le fuseau du serveur. */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
