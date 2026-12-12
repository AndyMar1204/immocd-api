package cd.immo.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Format standard des erreurs retournées par l'API")
public class ApiError {

    private final LocalDateTime timestamp;
    @Schema(example = "404")
    private final int status;
    @Schema(example = "Not Found")
    private final String error;
    @Schema(description = "Code d'erreur applicatif stable, exploitable côté client", example = "RESOURCE_NOT_FOUND")
    private final String code;
    @Schema(example = "Annonce introuvable (id=42).")
    private final String message;
    @Schema(example = "/api/properties/42")
    private final String path;
    @Schema(description = "Détail des erreurs de validation (par champ)")
    private final List<FieldViolation> fieldErrors;

    public record FieldViolation(String field, String message) {
    }

    public static ApiError of(HttpStatus status, String code, String message, String path,
                              List<FieldViolation> fieldErrors) {
        return ApiError.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.getReasonPhrase())
                .code(code)
                .message(message)
                .path(path)
                .fieldErrors(fieldErrors)
                .build();
    }
}
