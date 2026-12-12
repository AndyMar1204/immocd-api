package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Coordonnées d'une personne liée à une demande de visite")
public record ContactSummary(
        Long id,
        String fullName,
        @Schema(description = "Téléphone ; pour le propriétaire, visible du demandeur uniquement une fois la visite acceptée")
        String phone,
        @Schema(description = "E-mail ; mêmes règles de visibilité que le téléphone")
        String email,
        String profilePhotoUrl
) {
}
