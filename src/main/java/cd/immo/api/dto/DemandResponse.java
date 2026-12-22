package cd.immo.api.dto;

import cd.immo.api.enums.*;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Demande de bien")
public record DemandResponse(
        Long id,
        @Schema(description = "Demandeur. Un annonceur ne voit que son prénom ; coordonnées réservées au demandeur et aux ADMIN")
        ContactSummary requester,
        TransactionType transactionType,
        PropertyType propertyType,
        String city,
        String neighborhood,
        BigDecimal maxBudget,
        CurrencyCode currency,
        Integer minBedrooms,
        String description,
        DemandDeadline deadline,
        DemandStatus status,
        String rejectionReason,
        LocalDateTime publishedAt,
        LocalDateTime expiresAt,
        @Schema(description = "Propositions reçues ; pour un annonceur, seulement les siennes") long proposalCount,
        @Schema(description = "Statuts que l'utilisateur courant peut appliquer") List<DemandStatus> allowedTransitions,
        @Schema(description = "true : l'utilisateur courant peut prolonger la demande") boolean canExtend,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
