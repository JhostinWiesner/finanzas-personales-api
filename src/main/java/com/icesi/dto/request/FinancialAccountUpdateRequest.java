package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record FinancialAccountUpdateRequest(
        @NotNull(message = "El tipo de cuenta es obligatorio.")
        Long accountTypeId,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.")
        String name,

        @NotBlank(message = "El estado es obligatorio.")
        @Pattern(regexp = "A|R", message = "El estado debe ser A o R.")
        String status
) {
}
