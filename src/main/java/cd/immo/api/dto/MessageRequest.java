package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Message d'une discussion")
public record MessageRequest(
        @NotBlank(message = "Le message est vide")
        @Size(max = 2000, message = "Le message ne doit pas dépasser 2000 caractères")
        String body
) {
}
