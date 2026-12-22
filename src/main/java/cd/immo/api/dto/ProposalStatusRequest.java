package cd.immo.api.dto;

import cd.immo.api.enums.ProposalStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Réponse du demandeur : ACCEPTED (partage les numéros) ou DECLINED (ferme la discussion)")
public record ProposalStatusRequest(@NotNull(message = "Le nouveau statut est obligatoire") ProposalStatus status) {
}
