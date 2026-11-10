package com.icesi.util;

import com.icesi.exception.ValidationException;

import java.time.YearMonth;

public final class PeriodPolicy {

    private static final int MIN_MONTH = 1;
    private static final int MAX_MONTH = 12;
    private static final int MIN_YEAR = 1000;
    private static final int MAX_YEAR = 9999;

    private PeriodPolicy() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static void validate(Integer month, Integer year) {
        if (month != null && (month < MIN_MONTH || month > MAX_MONTH)) {
            throw new ValidationException("El mes debe estar entre 1 y 12.");
        }
        if (year != null && (year < MIN_YEAR || year > MAX_YEAR)) {
            throw new ValidationException("El año debe tener 4 dígitos.");
        }
    }

    public static YearMonth resolve(Integer month, Integer year, BusinessClock clock) {
        YearMonth current = clock.currentMonth();
        return YearMonth.of(year != null ? year : current.getYear(), month != null ? month : current.getMonthValue());
    }
}
