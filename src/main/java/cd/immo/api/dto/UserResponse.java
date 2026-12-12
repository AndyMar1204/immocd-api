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
        @Schema(description = "URL relative de la photo de profil", example = "/files/profiles/user-1-abc.jpg")
        String profilePhotoUrl,
        @Schema(description = "Compte actif ou désactivé")
        boolean enabled,
        LocalDateTime createdAt
) {
}
