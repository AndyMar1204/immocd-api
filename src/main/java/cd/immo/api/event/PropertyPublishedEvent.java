package cd.immo.api.event;

/**
 * Publié quand une annonce est mise en ligne (validation par un administrateur ou création par un ADMIN).
 * Écouté par les recherches enregistrées pour prévenir les locataires / acheteurs intéressés.
 */
public record PropertyPublishedEvent(Long propertyId) {
}
