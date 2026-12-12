package cd.immo.api.dto;

import cd.immo.api.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

@Schema(description = "Données d'inscription (ou de création par un administrateur) d'un utilisateur")
public record RegisterRequest(
        @Schema(description = "Prénom", example = "Josué")
        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne doit pas dépasser 100 caractères")
        String firstName,

        @Schema(description = "Nom", example = "Andema")
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String lastName,

        @Schema(description = "Adresse e-mail (unique)", example = "josue@example.cd")
        @NotBlank(message = "L'adresse e-mail est obligatoire")
        @Email(message = "L'adresse e-mail est invalide")
        @Size(max = 150, message = "L'adresse e-mail ne doit pas dépasser 150 caractères")
        String email,

        @Schema(description = "Numéro de téléphone", example = "+243970000000")
        @Pattern(regexp = "^\\+?[0-9 ()-]{7,20}$", message = "Le numéro de téléphone est invalide")
        String phone,

        @Schema(description = "Mot de passe (8 caractères minimum, au moins une lettre et un chiffre)", example = "Motdepasse1")
        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 8, max = 72, message = "Le mot de passe doit contenir entre 8 et 72 caractères")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "Le mot de passe doit contenir au moins une lettre et un chiffre")
        String password,

        @Schema(description = "Rôle demandé (ADMIN interdit à l'inscription publique)", example = "BUYER")
        @NotNull(message = "Le rôle est obligatoire")
        Role role
) {
}
