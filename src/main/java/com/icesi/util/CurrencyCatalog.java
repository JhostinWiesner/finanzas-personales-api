package com.icesi.util;

import com.icesi.exception.ValidationException;

import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Única fuente de las monedas válidas (RN-03): las que el JDK asigna hoy a algún país ISO, sin los códigos que
 * empiezan por {@code X} (metales, fondos y códigos de prueba). Nombre y símbolo se calculan en {@code es-CO}.
 * No sale de ninguna tabla; la lista depende de la versión del JDK.
 */
public final class CurrencyCatalog {

    private static final Locale LOCALE = Locale.forLanguageTag("es-CO");
    private static final List<CurrencyOption> OPTIONS = loadOptions();
    private static final Map<String, CurrencyOption> BY_CODE = OPTIONS.stream()
            .collect(Collectors.toUnmodifiableMap(CurrencyOption::code, Function.identity()));

    private CurrencyCatalog() {
    }

    /** Monedas válidas, ordenadas por nombre. */
    public static List<CurrencyOption> all() {
        return OPTIONS;
    }

    /** Si el código está en la lista; no distingue mayúsculas ni espacios en los extremos. */
    public static boolean isSupported(String code) {
        return code != null && BY_CODE.containsKey(normalize(code));
    }

    /** El código en mayúsculas y recortado, o {@link ValidationException} si falta o no está en la lista. */
    public static String require(String code) {
        if (code == null || code.isBlank()) {
            throw new ValidationException("La moneda es obligatoria.");
        }
        if (!isSupported(code)) {
            throw new ValidationException("La moneda no es válida.");
        }
        return normalize(code);
    }

    /** Nombre de un código ya guardado, aunque haya dejado de estar vigente; {@code null} si no hay código. */
    public static String nameOf(String code) {
        return code == null ? null : capitalize(Currency.getInstance(normalize(code)).getDisplayName(LOCALE));
    }

    /** Símbolo de un código ya guardado; {@code null} si no hay código. */
    public static String symbolOf(String code) {
        return code == null ? null : Currency.getInstance(normalize(code)).getSymbol(LOCALE);
    }

    private static List<CurrencyOption> loadOptions() {
        Collator collator = Collator.getInstance(LOCALE);
        return Arrays.stream(Locale.getISOCountries())
                .map(country -> Currency.getInstance(new Locale.Builder().setRegion(country).build()))
                .filter(Objects::nonNull)
                .map(Currency::getCurrencyCode)
                .filter(code -> !code.startsWith("X"))
                .distinct()
                .map(code -> new CurrencyOption(code, nameOf(code), symbolOf(code)))
                .sorted(Comparator.comparing(CurrencyOption::name, collator).thenComparing(CurrencyOption::code))
                .toList();
    }

    private static String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static String capitalize(String text) {
        return text.substring(0, 1).toUpperCase(LOCALE) + text.substring(1);
    }

    public record CurrencyOption(String code, String name, String symbol) {
    }
}
