package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Nombre de notifications non lues (badge de la cloche)")
public record UnreadCountResponse(long count) {
}
