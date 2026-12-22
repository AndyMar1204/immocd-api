package cd.immo.api.dto;

import cd.immo.api.enums.DemandDeadline;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Prolongation d'une demande de bien, à partir d'aujourd'hui")
public record DemandExtendRequest(@NotNull(message = "Le délai est obligatoire") DemandDeadline deadline) {
}
