package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Adresse détaillée d'un bien")
public record AddressDto(
        @Schema(description = "Pays (RDC par défaut)", example = "RDC")
        @Size(max = 60) String country,

        @Schema(example = "Sud-Kivu")
        @NotBlank(message = "La province est obligatoire")
        @Size(max = 80) String province,

        @Schema(example = "Bukavu")
        @NotBlank(message = "La ville est obligatoire")
        @Size(max = 80) String city,

        @Schema(description = "Commune", example = "Ibanda")
        @Size(max = 80) String commune,

        @Schema(description = "Quartier", example = "Nyalukemba")
        @NotBlank(message = "Le quartier est obligatoire")
        @Size(max = 100) String neighborhood,

        @Schema(description = "Avenue ou rue", example = "Avenue Patrice Lumumba")
        @Size(max = 150) String street,

        @Schema(description = "Numéro de parcelle / de rue", example = "12")
        @Size(max = 20) String streetNumber,

        @Schema(description = "Point de repère", example = "Près de la station Engen")
        @Size(max = 200) String landmark,

        @DecimalMin(value = "-90.0", message = "Latitude invalide")
        @DecimalMax(value = "90.0", message = "Latitude invalide")
        Double latitude,

        @DecimalMin(value = "-180.0", message = "Longitude invalide")
        @DecimalMax(value = "180.0", message = "Longitude invalide")
        Double longitude
) {
}
