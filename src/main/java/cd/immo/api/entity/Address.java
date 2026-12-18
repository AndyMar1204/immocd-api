package cd.immo.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

/** Adresse détaillée d'un bien (intégrée à la table des annonces). */
@Embeddable
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Address {


    @Column(name = "country", nullable = false, length = 60)
    private String country;

    @Column(name = "province", nullable = false, length = 80)
    private String province;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    /** Commune (ou territoire / secteur). */
    @Column(name = "commune", length = 80)
    private String commune;

    /** Quartier. */
    @Column(name = "neighborhood", nullable = false, length = 100)
    private String neighborhood;

    /** Avenue ou rue. */
    @Column(name = "street", length = 150)
    private String street;

    @Column(name = "street_number", length = 20)
    private String streetNumber;

    /** Point de repère. */
    @Column(name = "landmark", length = 200)
    private String landmark;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;
}
