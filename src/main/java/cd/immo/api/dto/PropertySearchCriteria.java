package cd.immo.api.dto;

import cd.immo.api.enums.CurrencyCode;
import cd.immo.api.enums.PropertyType;
import cd.immo.api.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Critères de recherche d'annonces (tous optionnels)")
public record PropertySearchCriteria(
        @Schema(description = "Mot-clé recherché dans le titre et la description") String keyword,
        @Schema(description = "Type de bien") PropertyType propertyType,
        @Schema(description = "Vente (SALE) ou location (RENT)") TransactionType transactionType,
        @Schema(description = "Province", example = "Sud-Kivu") String province,
        @Schema(description = "Ville", example = "Bukavu") String city,
        @Schema(description = "Commune") String commune,
        @Schema(description = "Quartier") String neighborhood,
        @Schema(description = "Devise du prix") CurrencyCode currency,
        @Schema(description = "Prix minimum") BigDecimal minPrice,
        @Schema(description = "Prix maximum") BigDecimal maxPrice,
        @Schema(description = "Nombre minimum de chambres") Integer minBedrooms,
        @Schema(description = "Surface minimale (m²)") Double minSurface,
        @Schema(description = "Surface maximale (m²)") Double maxSurface
) {
}
