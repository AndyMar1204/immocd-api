package cd.immo.api.dto;

import cd.immo.api.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Informations demandées une seule fois, après une première connexion avec Google")
public record CompleteProfileRequest(
        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne doit pas dépasser 100 caractères")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String lastName,

        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Le numéro de téléphone est invalide")
        String phone,

        @Schema(description = "Type de compte (ADMIN interdit)", example = "TENANT")
        @NotNull(message = "Le type de compte est obligatoire")
        Role role
) {
}
