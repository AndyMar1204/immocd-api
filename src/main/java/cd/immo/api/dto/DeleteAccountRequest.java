package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Confirmation de suppression du compte")
public record DeleteAccountRequest(
        @Schema(description = "Mot de passe actuel, requis si le compte en a un", example = "MonMotDePasse123")
        String currentPassword,

        @Schema(description = "ID Token Google, requis pour un compte Google sans mot de passe")
        String googleIdToken
) {
}