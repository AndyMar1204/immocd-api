package cd.immo.api.dto;

import cd.immo.api.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Représentation publique d'un utilisateur")
public record UserResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        Role role,
        @Schema(description = "URL de la photo de profil (relative, ou absolue pour une photo Google)", example = "/files/profiles/user-1-abc.jpg")
        String profilePhotoUrl,
        @Schema(description = "Compte actif ou désactivé")
        boolean enabled,
        @Schema(description = "false : compte Google sans mot de passe")
        boolean hasPassword,
        @Schema(description = "false : afficher l'écran « Compléter mon profil »")
        boolean profileCompleted,
        LocalDateTime createdAt
) {
}
