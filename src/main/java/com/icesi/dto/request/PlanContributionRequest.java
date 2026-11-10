package com.icesi.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record PlanContributionRequest(
    @NotNull(message = "La cuenta financiera es obligatoria.") @Positive(
        message = "El identificador de cuenta debe ser mayor que cero.") Long financialAccountId,
    @NotNull(message = "El monto es obligatorio.") @Positive(message = "El monto debe ser mayor que cero.")
    @Digits(integer = 12, fraction = 2, message = "El monto admite hasta 12 enteros y 2 decimales.")
    BigDecimal amount, @NotNull(message = "La fecha es obligatoria.") LocalDate date) {}
