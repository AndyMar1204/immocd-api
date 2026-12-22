package cd.immo.api.exception;

import org.springframework.http.HttpStatus;

/** Connexion Google non configurée, ou Google injoignable. */
public class GoogleLoginUnavailableException extends ApiException {

    public GoogleLoginUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "GOOGLE_LOGIN_UNAVAILABLE", message);
    }
}
