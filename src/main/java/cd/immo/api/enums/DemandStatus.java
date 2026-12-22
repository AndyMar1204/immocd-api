package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Statut d'une demande de bien : PENDING (en attente de validation), ACTIVE (visible des annonceurs), "
        + "REJECTED (rejetée par un administrateur), CLOSED (fermée par le demandeur), EXPIRED (délai dépassé)")
public enum DemandStatus {
    PENDING,
    ACTIVE,
    REJECTED,
    CLOSED,
    EXPIRED
}
