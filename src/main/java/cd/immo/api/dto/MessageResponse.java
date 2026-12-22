package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Message d'une discussion")
public record MessageResponse(
        Long id,
        @Schema(description = "true : envoyé par l'utilisateur courant") boolean mine,
        String body,
        Instant createdAt
) {
}
