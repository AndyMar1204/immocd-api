package cd.immo.api.dto;

import cd.immo.api.enums.*;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Proposition d'annonce et sa discussion, vues par l'utilisateur courant")
public record ProposalResponse(
        Long id,
        DemandInfo demand,
        PropertySummary property,
        @Schema(description = "L'autre personne ; téléphone null tant que le demandeur n'a pas accepté d'être contacté")
        ContactSummary contact,
        @Schema(description = "true : l'utilisateur courant est le demandeur") boolean requesterSide,
        ProposalStatus status,
        @Schema(description = "false : discussion fermée, ou annonceur en attente d'une réponse du demandeur") boolean canWrite,
        List<ProposalStatus> allowedTransitions,
        long unreadCount,
        Instant lastMessageAt,
        LocalDateTime createdAt
) {

    @Schema(description = "Rappel de la demande")
    public record DemandInfo(Long id, TransactionType transactionType, PropertyType propertyType, String city,
                             String neighborhood, BigDecimal maxBudget, CurrencyCode currency, DemandStatus status) {
    }
}
