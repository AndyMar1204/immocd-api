package cd.immo.api.dto;

import cd.immo.api.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Changement de rôle d'un utilisateur (administrateur)")
public record UpdateRoleRequest(
        @NotNull(message = "Le rôle est obligatoire")
        Role role
) {
}
