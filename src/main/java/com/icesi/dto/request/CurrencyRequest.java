package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CurrencyRequest(
        @NotBlank(message = "El código de la moneda es obligatorio.")
        @Pattern(regexp = "[A-Za-z]{3}", message = "El código debe tener exactamente 3 letras (A-Z).") String code,
        @NotBlank(message = "El nombre de la moneda es obligatorio.")
        @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.") String name,
        @NotBlank(message = "El símbolo de la moneda es obligatorio.")
        @Size(max = 5, message = "El símbolo no puede superar los 5 caracteres.") String symbol
) {
}
