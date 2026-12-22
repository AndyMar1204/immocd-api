package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Connexion avec Google")
public record GoogleLoginRequest(
        @Schema(description = "ID Token remis par Google à l'application. Il est vérifié puis oublié : il n'est jamais enregistré.")
        @NotBlank(message = "Le jeton Google est obligatoire")
        @Size(max = 4096, message = "Le jeton Google est invalide")
        String idToken,

        @Schema(description = "false : connecte seulement un compte existant, sans en créer (404 ACCOUNT_NOT_FOUND). Par défaut : true.",
                example = "true")
        Boolean createAccount
) {
    public boolean createAccountOrDefault() {
        return createAccount == null || createAccount;
    }
}
