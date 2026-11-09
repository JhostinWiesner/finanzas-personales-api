package com.icesi.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RF25 C-01: meses completos para la cuota mensual")
class SavingsMonthlyRequirementTest {
    @ParameterizedTest
    @CsvSource({
        "2026-11-09,2026-11-08,100,null",
        "2026-11-09,2026-11-09,100,100.00",
        "2026-11-09,2026-12-08,100,100.00",
        "2026-11-09,2026-12-09,100,100.00",
        "2026-11-09,2027-01-08,100,100.00",
        "2026-11-09,2027-01-09,100,50.00",
        "2026-11-09,2027-02-09,100,33.34",
        "2026-12-31,2027-01-30,100,100.00",
        "2028-01-31,2028-03-31,100,50.00",
        "2026-11-09,2027-02-09,0,0.00",
        "2026-11-09,2026-11-08,0,null"
    })
    @DisplayName("CA-06/07: vencimiento, fracciones de mes, año nuevo, bisiesto y centavos")
    void completeMonths(String current, String deadline, String remaining, String expected) {
        var result = SavingsPlanServiceImpl.monthlyRequired(new BigDecimal(remaining),
            LocalDate.parse(current), LocalDate.parse(deadline));
        if (expected.equals("null")) assertNull(result);
        else assertEquals(new BigDecimal(expected), result);
    }
}
