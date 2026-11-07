package com.icesi.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsPlanRequest(@NotBlank(message = "El nombre es obligatorio.") @Size(max = 100,
                                     message = "El nombre admite hasta 100 caracteres.") String name,
    @Size(max = 255, message = "La descripción admite hasta 255 caracteres.") String description,
    @NotNull(message = "El monto es obligatorio.") @Positive(message = "El monto debe ser mayor que cero.")
    @Digits(integer = 12, fraction = 2, message = "El monto admite hasta 12 enteros y 2 decimales.")
    BigDecimal targetAmount, @NotNull(message = "La fecha objetivo es obligatoria.") LocalDate targetDate,
    @NotBlank(message = "El indicador compartido es obligatorio.") @Pattern(
        regexp = "[SN]", message = "El indicador compartido debe ser S o N.") String shared) {}
