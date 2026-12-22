package cd.immo.api.exception;

/** Inscription par mot de passe avec un e-mail déjà inscrit via Google. */
public class EmailRegisteredWithGoogleException extends ConflictException {

    public EmailRegisteredWithGoogleException() {
        super("EMAIL_REGISTERED_WITH_GOOGLE",
                "Cette adresse e-mail est déjà inscrite avec Google. Utilisez « Continuer avec Google ».");
    }
}
