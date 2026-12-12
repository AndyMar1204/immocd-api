package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Refresh token à échanger ou à révoquer")
public record RefreshTokenRequest(
        @NotBlank(message = "Le refresh token est obligatoire")
        @Size(max = 200)
        String refreshToken
) {
}
