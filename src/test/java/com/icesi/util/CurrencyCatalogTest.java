package com.icesi.util;

import com.icesi.exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.text.Collator;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CurrencyCatalog")
class CurrencyCatalogTest {

    private static List<String> codes() {
        return CurrencyCatalog.all().stream().map(CurrencyCatalog.CurrencyOption::code).toList();
    }

    @Test
    @DisplayName("CA-05 / RN-03: incluye las monedas vigentes y excluye las retiradas y las que empiezan por X")
    void listsCurrentCurrencies() {
        List<String> codes = codes();

        assertTrue(codes.containsAll(List.of("COP", "USD", "EUR", "MXN", "JPY")));
        assertFalse(codes.contains("DEM"));
        assertTrue(codes.stream().noneMatch(code -> code.startsWith("X")));
        assertEquals(codes.size(), codes.stream().distinct().count());
    }

    @Test
    @DisplayName("CA-05: nombre en español con mayúscula inicial, símbolo en es-CO y orden por nombre")
    void namesInSpanishSortedByName() {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("es-CO"));
        List<String> names = CurrencyCatalog.all().stream().map(CurrencyCatalog.CurrencyOption::name).toList();

        assertEquals(names.stream().sorted(collator).toList(), names);
        assertEquals("Peso colombiano", CurrencyCatalog.nameOf("COP"));
        assertEquals("$", CurrencyCatalog.symbolOf("COP"));
        assertEquals("US$", CurrencyCatalog.symbolOf("USD"));
    }

    @Test
    @DisplayName("Un código retirado ya guardado conserva nombre; sin código no hay nombre ni símbolo")
    void describesStoredCodes() {
        assertFalse(CurrencyCatalog.nameOf("DEM").isBlank());
        assertNull(CurrencyCatalog.nameOf(null));
        assertNull(CurrencyCatalog.symbolOf(null));
    }

    @Test
    @DisplayName("CA-08: el código se acepta sin distinguir mayúsculas ni espacios y se devuelve en mayúsculas")
    void normalizesCode() {
        assertEquals("USD", CurrencyCatalog.require(" usd "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"XYZ", "XAU", "DEM", "co", "pesos"})
    @DisplayName("CA-08: rechaza un código que no está en la lista")
    void rejectsUnsupported(String code) {
        assertFalse(CurrencyCatalog.isSupported(code));
        ValidationException ex = assertThrows(ValidationException.class, () -> CurrencyCatalog.require(code));
        assertEquals("La moneda no es válida.", ex.getMessage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    @DisplayName("CA-07: la moneda es obligatoria")
    void rejectsMissing(String code) {
        assertFalse(CurrencyCatalog.isSupported(code));
        ValidationException ex = assertThrows(ValidationException.class, () -> CurrencyCatalog.require(code));
        assertEquals("La moneda es obligatoria.", ex.getMessage());
    }

    @Test
    @DisplayName("@SupportedCurrency deja el vacío a @NotBlank y rechaza un código inválido")
    void constraint() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        assertTrue(validator.validate(new Sample(null)).isEmpty());
        assertTrue(validator.validate(new Sample("")).isEmpty());
        assertTrue(validator.validate(new Sample("cop")).isEmpty());
        assertEquals("La moneda no es válida.", validator.validate(new Sample("DEM")).iterator().next().getMessage());
    }

    private record Sample(@SupportedCurrency String code) {
    }
}
