package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Type de transaction : SALE (vente / achat) ou RENT (location)")
public enum TransactionType {
    SALE,
    RENT
}
