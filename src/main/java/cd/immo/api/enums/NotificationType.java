package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Type de notification (sert à choisir l'icône côté application)")
public enum NotificationType {
    /** Propriétaire : une nouvelle demande de visite est arrivée. */
    VISIT_REQUESTED,
    /** Demandeur : sa visite est acceptée. */
    VISIT_ACCEPTED,
    /** Demandeur : sa visite est refusée. */
    VISIT_DECLINED,
    /** Propriétaire ou demandeur : la visite est annulée par l'autre partie (ou le bien n'est plus disponible). */
    VISIT_CANCELLED,
    /** Demandeur : la visite est marquée comme effectuée. */
    VISIT_COMPLETED,
    /** Propriétaire : son annonce est validée et publiée. */
    PROPERTY_PUBLISHED,
    /** Propriétaire : son annonce est rejetée (motif dans le texte). */
    PROPERTY_REJECTED,
    /** Administrateur : une annonce attend la modération. */
    PROPERTY_PENDING_REVIEW,
    /** Locataire / acheteur : une nouvelle annonce correspond à une recherche enregistrée. */
    SAVED_SEARCH_MATCH
}
