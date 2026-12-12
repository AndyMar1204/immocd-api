package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

@Schema(description = "Nouvel ordre des photos : tous les identifiants de photos de l'annonce, la première devenant la couverture")
public record PhotoOrderRequest(
        @NotEmpty(message = "La liste des photos est obligatoire")
        List<Long> photoIds
) {
}
