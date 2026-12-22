package cd.immo.api.dto;

import cd.immo.api.enums.NotificationType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Notification de l'utilisateur connecté")
public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String body,
        @Schema(description = "Route de l'application à ouvrir, ex. /mon-espace/visites") String link,
        Long propertyId,
        boolean read,
        LocalDateTime readAt,
        LocalDateTime createdAt
) {
}
