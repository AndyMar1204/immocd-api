package cd.immo.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Photo d'une annonce")
public record PhotoResponse(
        Long id,
        @Schema(description = "URL relative de la version principale (1600 px max)", example = "/files/properties/12/ab12-lg.jpg")
        String url,
        @Schema(description = "URL relative de la vignette (400 px max) : à utiliser dans les listes", example = "/files/properties/12/ab12-sm.jpg")
        String thumbnailUrl,
        Integer width,
        Integer height,
        @Schema(description = "Ordre d'affichage, 0 = couverture")
        int position
) {
}
