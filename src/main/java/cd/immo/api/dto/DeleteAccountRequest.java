package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Confirmation de suppression du compte")
public record DeleteAccountRequest(
        @NotBlank(message = "Le mot de passe actuel est obligatoire")
        @Schema(description = "Mot de passe actuel, requis pour confirmer la suppression", example = "MonMotDePasse123")
        String currentPassword
) {
}