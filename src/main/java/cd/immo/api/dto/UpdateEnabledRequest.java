package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Activation ou désactivation d'un compte (administrateur)")
public record UpdateEnabledRequest(
        @Schema(description = "true pour activer, false pour désactiver")
        @NotNull(message = "La valeur 'enabled' est obligatoire")
        Boolean enabled
) {
}
