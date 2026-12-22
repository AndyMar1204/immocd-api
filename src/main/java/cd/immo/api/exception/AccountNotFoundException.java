package cd.immo.api.exception;

import org.springframework.http.HttpStatus;

public class AccountNotFoundException extends ApiException {

    public AccountNotFoundException() {
        super(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Aucun compte Immo CD n'est associé à ce compte Google.");
    }
}
