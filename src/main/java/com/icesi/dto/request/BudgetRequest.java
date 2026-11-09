package com.icesi.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record BudgetRequest(
        @NotNull(message = "La categoría es obligatoria.")
        Long categoryId,

        @NotNull(message = "El mes es obligatorio.")
        @Min(value = 1, message = "El mes debe estar entre 1 y 12.")
        @Max(value = 12, message = "El mes debe estar entre 1 y 12.")
        Integer month,

        @NotNull(message = "El año es obligatorio.")
        @Min(value = 1000, message = "El año debe tener 4 dígitos.")
        @Max(value = 9999, message = "El año debe tener 4 dígitos.")
        Integer year,

        @NotNull(message = "El tope es obligatorio.")
        @Positive(message = "El tope debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El tope admite máximo 2 decimales.")
        BigDecimal capAmount
) {
}
