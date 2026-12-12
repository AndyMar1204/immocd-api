package cd.immo.api.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Base de toutes les exceptions métier : porte le statut HTTP et un code applicatif stable. */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
