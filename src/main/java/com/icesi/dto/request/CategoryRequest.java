package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.")
        String name,

        @NotBlank(message = "El tipo es obligatorio.")
        @Pattern(regexp = "I|G", message = "El tipo debe ser I o G.")
        String type,

        Boolean global
) {
}
