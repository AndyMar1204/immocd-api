package cd.immo.api.dto;

import cd.immo.api.enums.VisitRequestStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Demande de visite")
public record VisitRequestResponse(
        Long id,
        PropertySummary property,
        ContactSummary requester,
        ContactSummary owner,
        VisitRequestStatus status,
        LocalDateTime preferredAt,
        LocalDateTime confirmedAt,
        String message,
        String ownerMessage,
        @Schema(description = "Statuts que l'utilisateur courant peut appliquer : l'interface n'affiche que ces actions")
        List<VisitRequestStatus> allowedTransitions,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
