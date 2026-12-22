package cd.immo.api.security;

/**
 * Identité lue dans un ID Token Google déjà vérifié.
 *
 * @param subject       identifiant Google, stable même si l'utilisateur change d'adresse
 * @param hostedDomain  domaine Google Workspace, ou {@code null} pour un compte personnel
 */
public record GoogleIdentity(String subject, String email, boolean emailVerified, String hostedDomain,
                             String firstName, String lastName, String pictureUrl) {

    /**
     * Google garantit-il que cette personne possède l'adresse aujourd'hui ? Vrai pour Gmail et Google Workspace.
     * Pour un compte Google créé avec une adresse d'un autre fournisseur, l'adresse a pu changer de propriétaire
     * depuis sa vérification.
     */
    public boolean ownsEmail() {
        return emailVerified && (email.endsWith("@gmail.com") || hostedDomain != null);
    }
}
