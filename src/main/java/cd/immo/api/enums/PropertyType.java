package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Type de bien immobilier")
public enum PropertyType {
    MAISON,
    TERRAIN,
    BUREAU,
    BOUTIQUE,
    ENTREPOT,
    IMMEUBLE
}
