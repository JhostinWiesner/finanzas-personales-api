package com.icesi.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record ConfirmBudgetSuggestionRequest(
        @NotNull(message = "El mes es obligatorio.")
        @Min(value = 1, message = "El mes debe estar entre 1 y 12.")
        @Max(value = 12, message = "El mes debe estar entre 1 y 12.")
        Integer month,

        @NotNull(message = "El año es obligatorio.")
        @Min(value = 1000, message = "El año debe tener 4 dígitos.")
        @Max(value = 9999, message = "El año debe tener 4 dígitos.")
        Integer year,

        @NotEmpty(message = "Debe enviar al menos un presupuesto.")
        @Valid
        List<BudgetSuggestionItemRequest> items
) {
}
