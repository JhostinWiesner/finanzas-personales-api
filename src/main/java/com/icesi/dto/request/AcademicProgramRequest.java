package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AcademicProgramRequest(
        @NotBlank(message = "El nombre del programa académico es obligatorio.")
        @Size(max = 100, message = "El nombre no puede superar los 100 caracteres.") String name
) {
}
