package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @NotBlank(message = "El nombre completo es obligatorio.")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres.") String fullName,
        @Size(max = 1024, message = "La foto no puede superar 1024 caracteres.")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "La foto debe ser una URL http o https.") String photo
) {
}
