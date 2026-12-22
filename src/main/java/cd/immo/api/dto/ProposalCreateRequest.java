package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Annonce proposée en réponse à une demande")
public record ProposalCreateRequest(
        @NotNull(message = "Choisissez une annonce")
        Long propertyId,

        @Schema(description = "Premier message de la discussion (facultatif)")
        @Size(max = 2000, message = "Le message ne doit pas dépasser 2000 caractères")
        String message
) {
}
