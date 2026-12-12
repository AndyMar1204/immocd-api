package cd.immo.api.dto;

import cd.immo.api.enums.VisitRequestStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "Réponse à une demande de visite ou annulation")
public record VisitRequestStatusRequest(
        @NotNull(message = "Le nouveau statut est obligatoire")
        VisitRequestStatus status,

        @Schema(description = "Message (motif de refus, consignes d'accès…)", example = "Rendez-vous devant le portail bleu.")
        @Size(max = 500, message = "Le message ne doit pas dépasser 500 caractères")
        String message,

        @Schema(description = "Pour ACCEPTED uniquement : autre date proposée (sinon la date souhaitée est retenue)")
        @Future(message = "La date de visite doit être dans le futur")
        LocalDateTime confirmedAt
) {
}
