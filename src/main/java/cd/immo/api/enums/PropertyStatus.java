package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Statut d'une annonce : PENDING (en attente de modération), PUBLISHED (publiée), "
        + "RESERVED (réservée), SOLD (vendue), RENTED (louée), REJECTED (rejetée)")
public enum PropertyStatus {
    PENDING,
    PUBLISHED,
    RESERVED,
    SOLD,
    RENTED,
    REJECTED
}
