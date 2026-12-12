package cd.immo.api.entity;

import cd.immo.api.enums.CurrencyCode;
import cd.immo.api.enums.PropertyStatus;
import cd.immo.api.enums.PropertyType;
import cd.immo.api.enums.TransactionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Annonce immobilière (vente ou location). */
@Entity
@Table(name = "properties", indexes = {
        @Index(name = "idx_property_status", columnList = "status"),
        @Index(name = "idx_property_owner", columnList = "owner_id"),
        @Index(name = "idx_property_city", columnList = "city"),
        @Index(name = "idx_property_type", columnList = "property_type"),
        @Index(name = "idx_property_status_published", columnList = "status, published_at")
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Property {

    /** Nombre maximal de photos par annonce. */
    public static final int MAX_PHOTOS = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "property_type", nullable = false, length = 20)
    private PropertyType propertyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 10)
    private TransactionType transactionType;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private CurrencyCode currency;

    @Column(name = "surface_area")
    private Double surfaceArea;

    private Integer bedrooms;

    private Integer bathrooms;

    @Embedded
    private Address address;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, foreignKey = @ForeignKey(name = "fk_property_owner"))
    private User owner;

    /** Photos, dans l'ordre d'affichage (la première est la couverture). */
    @Builder.Default
    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC, id ASC")
    @BatchSize(size = 50)
    private List<PropertyPhoto> photos = new ArrayList<>();

    /**
     * Ancien stockage des photos (liste d'URL dans une seule colonne). Conservé uniquement pour la migration
     * automatique vers {@link #photos} au démarrage ({@code PropertyPhotoMigration}) ; ne plus l'utiliser.
     */
    @Deprecated
    @Builder.Default
    @Column(name = "property_photo_urls", length = 500)
    private List<String> legacyPhotoUrls = new ArrayList<>();

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PropertyStatus status = PropertyStatus.PENDING;

    /** Renseigné uniquement lorsque l'annonce est rejetée par un administrateur. */
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    /** Date de la (dernière) mise en ligne : sert aux alertes « nouvelles annonces ». */
    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /** Ajoute une photo en dernière position. */
    public void addPhoto(PropertyPhoto photo) {
        photo.setProperty(this);
        photo.setPosition(photos.size());
        photos.add(photo);
    }

    /** Retire une photo et renumérote les suivantes. */
    public void removePhoto(PropertyPhoto photo) {
        photos.remove(photo);
        renumberPhotos();
    }

    public void renumberPhotos() {
        for (int i = 0; i < photos.size(); i++) {
            photos.get(i).setPosition(i);
        }
    }

    public PropertyPhoto coverPhoto() {
        return photos.isEmpty() ? null : photos.get(0);
    }
}
