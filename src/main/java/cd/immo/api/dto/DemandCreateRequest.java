package cd.immo.api.dto;

import cd.immo.api.enums.CurrencyCode;
import cd.immo.api.enums.DemandDeadline;
import cd.immo.api.enums.PropertyType;
import cd.immo.api.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

@Schema(description = "Bien recherché")
public record DemandCreateRequest(
        @Schema(description = "SALE (acheter) ou RENT (louer)")
        @NotNull(message = "Précisez si vous voulez acheter ou louer")
        TransactionType transactionType,

        @NotNull(message = "Le type de bien est obligatoire")
        PropertyType propertyType,

        @Schema(example = "Bukavu")
        @NotBlank(message = "La ville est obligatoire")
        @Size(max = 80, message = "La ville ne doit pas dépasser 80 caractères")
        String city,

        @Schema(example = "Nyalukemba")
        @Size(max = 100, message = "Le quartier ne doit pas dépasser 100 caractères")
        String neighborhood,

        @Schema(description = "Budget maximum (par mois pour une location)", example = "400")
        @NotNull(message = "Le budget est obligatoire")
        @DecimalMin(value = "0.0", inclusive = false, message = "Le budget doit être supérieur à 0")
        @Digits(integer = 13, fraction = 2, message = "Budget invalide")
        BigDecimal maxBudget,

        @Schema(description = "Devise du budget (USD par défaut)")
        CurrencyCode currency,

        @Min(value = 0, message = "Nombre de chambres invalide")
        @Max(value = 50, message = "Nombre de chambres invalide")
        Integer minBedrooms,

        @Schema(description = "Précisions", example = "Avec eau courante et parking.")
        @Size(max = 1000, message = "La description ne doit pas dépasser 1000 caractères")
        String description,

        @NotNull(message = "Le délai est obligatoire")
        DemandDeadline deadline
) {
}
