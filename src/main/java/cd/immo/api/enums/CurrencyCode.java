package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Devise du prix : USD (dollar américain) ou CDF (franc congolais)")
public enum CurrencyCode {
    USD,
    CDF
}
