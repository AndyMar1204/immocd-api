package cd.immo.api.exception;

public class EmailAlreadyUsedException extends ConflictException {

    public EmailAlreadyUsedException(String email) {
        super("EMAIL_ALREADY_USED", "L'adresse e-mail « " + email + " » est déjà utilisée.");
    }
}
