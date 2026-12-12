package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Création d'une recherche enregistrée")
public record SavedSearchRequest(
        @Schema(example = "Appartement 2 chambres à Ibanda")
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String name,

        @NotNull(message = "Les critères sont obligatoires")
        PropertySearchCriteria criteria
) {
}
