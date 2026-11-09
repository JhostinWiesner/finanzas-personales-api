package com.icesi.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record BudgetSuggestionItemRequest(
        @NotNull(message = "La categoría es obligatoria.")
        Long categoryId,

        @NotNull(message = "El tope es obligatorio.")
        @Positive(message = "El tope debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El tope admite máximo 2 decimales.")
        BigDecimal capAmount
) {
}
