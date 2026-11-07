package com.icesi.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record
    PlanParticipantRequest(@NotBlank(message = "El correo del destinatario es obligatorio.") @Email(
                               message = "El correo del destinatario debe ser válido.") String inviteeEmail,
        @Positive(message = "El monto debe ser mayor que cero.") @Digits(integer = 12, fraction = 2,
            message = "El monto admite hasta 12 enteros y 2 decimales.") BigDecimal individualGoal) {}
