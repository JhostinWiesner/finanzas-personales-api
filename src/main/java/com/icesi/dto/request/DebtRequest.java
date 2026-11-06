package com.icesi.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record DebtRequest(
        @NotBlank(message = "La contraparte es obligatoria.")
        @Size(max = 150, message = "La contraparte admite hasta 150 caracteres.") String counterparty,
        @NotBlank(message = "El tipo es obligatorio.")
        @Pattern(regexp = "[DA]", message = "El tipo debe ser D o A.") String type,
        @NotNull(message = "El monto es obligatorio.")
        @Positive(message = "El monto debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El monto admite hasta 12 enteros y 2 decimales.") BigDecimal totalAmount,
        @NotNull(message = "La fecha es obligatoria.") LocalDate originDate,
        @NotNull(message = "La fecha es obligatoria.") LocalDate dueDate,
        @Size(max = 255, message = "La descripción admite hasta 255 caracteres.") String description) {
}
