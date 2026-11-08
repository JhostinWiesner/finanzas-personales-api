package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SettingsRequest(
        Long academicProgramId,
        @NotBlank(message = "La moneda es obligatoria.")
        @Size(max = 3, message = "El código de la moneda debe tener 3 caracteres.") String currencyCode
) {
}
