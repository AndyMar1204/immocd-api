package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Recherche enregistrée")
public record SavedSearchResponse(
        Long id,
        String name,
        PropertySearchCriteria criteria,
        @Schema(description = "Annonces mises en ligne depuis la dernière consultation des résultats")
        long newCount,
        LocalDateTime lastCheckedAt,
        LocalDateTime createdAt
) {
}
