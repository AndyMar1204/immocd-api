package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Réponse d'authentification : jeton d'accès court + refresh token")
public record AuthResponse(
        @Schema(description = "Jeton JWT à envoyer dans l'en-tête Authorization: Bearer <jeton>")
        String accessToken,
        @Schema(example = "Bearer")
        String tokenType,
        @Schema(description = "Durée de validité du jeton d'accès en secondes", example = "900")
        long expiresIn,
        UserResponse user,
        @Schema(description = "Jeton opaque à échanger sur POST /api/auth/refresh quand le jeton d'accès expire "
                + "(code TOKEN_EXPIRED). À conserver en stockage sécurisé ; il change à chaque utilisation.")
        String refreshToken,
        @Schema(description = "Durée de validité du refresh token en secondes", example = "2592000")
        long refreshExpiresIn
) {
}
