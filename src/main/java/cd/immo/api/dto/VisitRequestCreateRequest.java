package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "Demande de visite d'un bien")
public record VisitRequestCreateRequest(
        @Schema(description = "Date et heure souhaitées (heure locale du bien)", example = "2026-12-05T10:00:00")
        @NotNull(message = "La date de visite souhaitée est obligatoire")
        @Future(message = "La date de visite doit être dans le futur")
        LocalDateTime preferredAt,

        @Schema(description = "Message au propriétaire", example = "Bonjour, je suis intéressé par l'appartement pour un bail d'un an.")
        @Size(max = 1000, message = "Le message ne doit pas dépasser 1000 caractères")
        String message
) {
}
