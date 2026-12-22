package cd.immo.api.dto;

import cd.immo.api.enums.DemandStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Validation, rejet ou fermeture d'une demande de bien")
public record DemandStatusRequest(
        @NotNull(message = "Le nouveau statut est obligatoire")
        DemandStatus status,

        @Schema(description = "Motif, obligatoire pour REJECTED")
        @Size(max = 500, message = "Le motif ne doit pas dépasser 500 caractères")
        String reason
) {
}
