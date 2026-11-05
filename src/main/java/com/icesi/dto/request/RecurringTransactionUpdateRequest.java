package com.icesi.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringTransactionUpdateRequest(
        @NotNull(message = "La cuenta es obligatoria.")
        Long financialAccountId,

        @NotNull(message = "La categoría es obligatoria.")
        Long categoryId,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.")
        String name,

        @Size(max = 255, message = "La descripción admite máximo 255 caracteres.")
        String description,

        @NotNull(message = "El monto es obligatorio.")
        @Positive(message = "El monto debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El monto admite máximo 12 enteros y 2 decimales.")
        BigDecimal amount,

        @NotBlank(message = "La frecuencia es obligatoria.")
        @Pattern(regexp = "S|Q|M|T|SM|A", message = "La frecuencia debe ser S, Q, M, T, SM o A.")
        String frequency,

        @NotNull(message = "La fecha de corte es obligatoria.")
        LocalDate cutoffDate,

        @NotNull(message = "La próxima fecha es obligatoria.")
        LocalDate nextDate,

        @NotBlank(message = "El estado es obligatorio.")
        @Pattern(regexp = "A|S|B", message = "El estado debe ser A, S o B.")
        String status
) {
}
