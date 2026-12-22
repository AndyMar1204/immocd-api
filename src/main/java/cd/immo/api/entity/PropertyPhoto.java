package cd.immo.api.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/** Photo d'une annonce : une version principale (1600 px max) et une vignette (400 px max), en JPEG. */
@Entity
@Table(name = "property_photos", indexes = @Index(name = "idx_photo_property_position", columnList = "property_id, position"))
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PropertyPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false, foreignKey = @ForeignKey(name = "fk_photo_property"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Property property;

    /** Clé de stockage de la version principale (ex. properties/12/2f1c…-lg.jpg). */
    @Column(name = "storage_key", nullable = false, length = 255)
    private String storageKey;

    /** Clé de stockage de la vignette (identique à storageKey pour une photo migrée sans vignette). */
    @Column(name = "thumbnail_key", nullable = false, length = 255)
    private String thumbnailKey;

    private Integer width;

    private Integer height;

    /** Ordre d'affichage ; 0 = photo de couverture. */
    @Column(nullable = false)
    private int position;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Dernier changement (ordre d'affichage, vignette). Accepte null : la colonne a été ajoutée à une table déjà
     * remplie ; {@code LegacySchemaUpgrader} reprend la date de création pour les anciennes photos.
     */
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
