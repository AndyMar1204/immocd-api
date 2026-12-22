package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Statut d'une proposition : PROPOSED (en attente), ACCEPTED (contact accepté, numéros partagés), "
        + "DECLINED (refusée, discussion fermée)")
public enum ProposalStatus {
    PROPOSED,
    ACCEPTED,
    DECLINED
}
