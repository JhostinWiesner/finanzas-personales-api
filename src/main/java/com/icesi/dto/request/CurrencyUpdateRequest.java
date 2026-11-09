package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Sin {@code code}: el código sale de la ruta y no se puede cambiar. */
public record CurrencyUpdateRequest(
        @NotBlank(message = "El nombre de la moneda es obligatorio.")
        @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.") String name,
        @NotBlank(message = "El símbolo de la moneda es obligatorio.")
        @Size(max = 5, message = "El símbolo no puede superar los 5 caracteres.") String symbol
) {
}
