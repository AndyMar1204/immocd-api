package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Statut d'une demande de visite : PENDING (en attente de réponse), ACCEPTED (acceptée), "
        + "DECLINED (refusée), CANCELLED (annulée), COMPLETED (visite effectuée)")
public enum VisitRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    CANCELLED,
    COMPLETED;

    public boolean isActive() {
        return this == PENDING || this == ACCEPTED;
    }
}
