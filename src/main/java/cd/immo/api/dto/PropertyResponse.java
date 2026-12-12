package cd.immo.api.dto;

import cd.immo.api.enums.*;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Annonce immobilière")
public record PropertyResponse(
        Long id,
        String title,
        String description,
        PropertyType propertyType,
        TransactionType transactionType,
        BigDecimal price,
        CurrencyCode currency,
        Double surfaceArea,
        Integer bedrooms,
        Integer bathrooms,
        AddressDto address,
        OwnerSummary owner,
        PropertyStatus status,
        @Schema(description = "Motif du rejet (uniquement si l'annonce est REJECTED)")
        String rejectionReason,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        @Schema(description = "URL des photos (version principale), dans l'ordre. Conservé pour compatibilité : préférer photoDetails")
        List<String> photos,
        @Schema(description = "Photos avec identifiant, vignette et dimensions")
        List<PhotoResponse> photoDetails,
        @Schema(description = "Vignette de la photo de couverture, ou null")
        String coverThumbnailUrl
) {

    @Schema(description = "Contact du propriétaire / de l'annonceur")
    public record OwnerSummary(
            @Schema(description = "Identifiant du propriétaire (owner_id)") Long id,
            String fullName,
            String phone,
            String profilePhotoUrl,
            Role role
    ) {
    }
}
