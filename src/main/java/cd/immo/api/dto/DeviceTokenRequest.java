package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Jeton Firebase Cloud Messaging de l'appareil")
public record DeviceTokenRequest(
        @NotBlank @Size(max = 512) String token,
        @Schema(description = "android, ios ou web", example = "android")
        @Pattern(regexp = "android|ios|web", message = "doit valoir android, ios ou web") String platform
) {
}
