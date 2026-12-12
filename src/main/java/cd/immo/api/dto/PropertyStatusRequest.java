package cd.immo.api.dto;

import cd.immo.api.enums.PropertyStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Changement de statut d'une annonce")
public record PropertyStatusRequest(
        @NotNull(message = "Le nouveau statut est obligatoire")
        PropertyStatus status,

        @Schema(description = "Motif (obligatoire pour un rejet)", example = "Photos et informations insuffisantes")
        @Size(max = 500, message = "Le motif ne doit pas dépasser 500 caractères")
        String reason
) {
}
