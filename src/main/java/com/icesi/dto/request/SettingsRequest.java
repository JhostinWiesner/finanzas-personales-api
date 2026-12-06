package com.icesi.dto.request;

import com.icesi.util.SupportedCurrency;
import jakarta.validation.constraints.NotBlank;

public record SettingsRequest(
        @NotBlank(message = "La moneda es obligatoria.")
        @SupportedCurrency String currencyCode
) {
}
