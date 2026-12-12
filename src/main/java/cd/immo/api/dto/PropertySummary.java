package cd.immo.api.dto;

import cd.immo.api.enums.CurrencyCode;
import cd.immo.api.enums.PropertyStatus;
import cd.immo.api.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Résumé d'une annonce (cartes, listes, demandes de visite)")
public record PropertySummary(
        Long id,
        String title,
        TransactionType transactionType,
        BigDecimal price,
        CurrencyCode currency,
        String city,
        String neighborhood,
        PropertyStatus status,
        @Schema(description = "URL relative de la vignette de couverture, ou null") String coverPhotoUrl
) {
}
