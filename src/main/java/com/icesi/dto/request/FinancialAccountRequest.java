package com.icesi.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record FinancialAccountRequest(
        @NotNull(message = "El tipo de cuenta es obligatorio.")
        Long accountTypeId,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.")
        String name,

        @NotNull(message = "El saldo inicial es obligatorio.")
        @PositiveOrZero(message = "El saldo inicial no puede ser negativo.")
        @Digits(integer = 12, fraction = 2, message = "El saldo inicial admite máximo 12 enteros y 2 decimales.")
        BigDecimal initialBalance
) {
}
