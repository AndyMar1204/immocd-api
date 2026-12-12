package cd.immo.api.dto;

import cd.immo.api.enums.CurrencyCode;
import cd.immo.api.enums.PropertyType;
import cd.immo.api.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

@Schema(description = "Données de création / modification d'une annonce")
public record PropertyRequest(
        @Schema(example = "Belle maison 4 chambres à Nyalukemba")
        @NotBlank(message = "Le titre est obligatoire")
        @Size(min = 5, max = 150, message = "Le titre doit contenir entre 5 et 150 caractères")
        String title,

        @Schema(example = "Maison spacieuse avec jardin, eau et électricité, proche des commerces.")
        @NotBlank(message = "La description est obligatoire")
        @Size(min = 20, max = 5000, message = "La description doit contenir entre 20 et 5000 caractères")
        String description,

        @NotNull(message = "Le type de bien est obligatoire")
        PropertyType propertyType,

        @NotNull(message = "Le type de transaction est obligatoire")
        TransactionType transactionType,

        @Schema(description = "Prix de vente, ou loyer mensuel pour une location", example = "85000")
        @NotNull(message = "Le prix est obligatoire")
        @DecimalMin(value = "0.0", inclusive = false, message = "Le prix doit être supérieur à 0")
        @Digits(integer = 13, fraction = 2, message = "Format de prix invalide")
        BigDecimal price,

        @Schema(description = "Devise (USD par défaut)", example = "USD")
        CurrencyCode currency,

        @Schema(description = "Surface en m²", example = "250")
        @Positive(message = "La surface doit être positive")
        Double surfaceArea,

        @PositiveOrZero(message = "Le nombre de chambres doit être positif ou nul")
        Integer bedrooms,

        @PositiveOrZero(message = "Le nombre de salles de bain doit être positif ou nul")
        Integer bathrooms,

        @NotNull(message = "L'adresse est obligatoire")
        @Valid
        AddressDto address
) {
}
