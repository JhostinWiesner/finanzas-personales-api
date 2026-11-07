package com.icesi.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionRequest(
        @NotNull(message = "La cuenta es obligatoria.")
        Long financialAccountId,

        @NotNull(message = "La categoría es obligatoria.")
        Long categoryId,

        @NotNull(message = "El monto es obligatorio.")
        @Positive(message = "El monto debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El monto admite máximo 12 enteros y 2 decimales.")
        BigDecimal amount,

        @NotNull(message = "La fecha es obligatoria.")
        LocalDate date,

        @Size(max = 255, message = "La descripción admite máximo 255 caracteres.")
        String description,

        @Size(max = 1024, message = "El soporte admite máximo 1024 caracteres.")
        String receiptImage
) {
}
