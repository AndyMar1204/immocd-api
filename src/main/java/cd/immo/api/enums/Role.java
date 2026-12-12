package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Rôle d'un utilisateur sur la plateforme : ADMIN (administration), AGENCY_OWNER (agence), "
        + "AGENT (agent immobilier), PROPERTY_OWNER (propriétaire / bailleur), BUYER (acheteur), "
        + "TENANT (locataire : recherche de biens en location)")
public enum Role {
    ADMIN,
    AGENCY_OWNER,
    AGENT,
    PROPERTY_OWNER,
    BUYER,
    TENANT;

    /** Rôles qui cherchent un bien (favoris, demandes de visite, recherches enregistrées). */
    public boolean isSeeker() {
        return this == BUYER || this == TENANT;
    }

    /** Rôles qui publient des annonces. */
    public boolean isPublisher() {
        return this == ADMIN || this == AGENCY_OWNER || this == AGENT || this == PROPERTY_OWNER;
    }
}
