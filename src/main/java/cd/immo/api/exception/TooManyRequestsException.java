package cd.immo.api.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** 429 : trop de tentatives ; {@link #getRetryAfterSeconds()} alimente l'en-tête Retry-After. */
@Getter
public class TooManyRequestsException extends ApiException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
                "Trop de tentatives. Réessayez dans " + retryAfterSeconds + " secondes.");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
