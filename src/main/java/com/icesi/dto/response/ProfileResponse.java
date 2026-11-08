package com.icesi.dto.response;

import java.time.LocalDate;
import java.util.List;

public record ProfileResponse(
        Long id,
        String email,
        String fullName,
        String photo,
        LocalDate registrationDate,
        List<String> roles,
        Long academicProgramId,
        String academicProgramName,
        String currencyCode,
        String currencyName,
        String currencySymbol
) {
}
