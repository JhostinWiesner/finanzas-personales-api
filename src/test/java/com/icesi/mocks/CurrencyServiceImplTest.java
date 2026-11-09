package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Currency;
import com.icesi.repository.ICurrencyRepository;
import com.icesi.repository.IUserSettingsRepository;
import com.icesi.service.impl.CurrencyServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para CurrencyServiceImpl")
class CurrencyServiceImplTest {

    @Mock
    private ICurrencyRepository currencyRepository;
    @Mock
    private IUserSettingsRepository userSettingsRepository;

    @InjectMocks
    private CurrencyServiceImpl service;

    @Test
    @DisplayName("findAll retorna las monedas ordenadas por código")
    void testFindAll() {
        Currency cop = Currency.builder().code("COP").name("Peso colombiano").symbol("$").build();
        when(currencyRepository.findAll(Sort.by("code"))).thenReturn(List.of(cop));

        List<Currency> result = service.findAll();

        assertEquals(1, result.size());
        assertEquals("COP", result.get(0).getCode());
    }

    @Test
    @DisplayName("findByCode normaliza el código y retorna la moneda existente")
    void testFindByCodeSuccess() {
        Currency usd = Currency.builder().code("USD").name("Dólar estadounidense").symbol("US$").build();
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(usd));

        assertEquals(usd, service.findByCode(" usd "));
    }

    @Test
    @DisplayName("findByCode lanza EntityNotFoundException si la moneda no existe")
    void testFindByCodeNotFound() {
        when(currencyRepository.findById("XYZ")).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class, () -> service.findByCode("xyz"));
        assertTrue(ex.getMessage().contains("XYZ"));
    }

    @Test
    @DisplayName("findByCode lanza ValidationException si el código es nulo o vacío")
    void testFindByCodeBlank() {
        assertThrows(ValidationException.class, () -> service.findByCode(null));
        assertThrows(ValidationException.class, () -> service.findByCode("   "));
        verifyNoInteractions(currencyRepository);
    }

    private Currency currency(String code, String name, String symbol) {
        return Currency.builder().code(code).name(name).symbol(symbol).build();
    }

    @Test
    @DisplayName("RN-10: findByCodeOrDefault resuelve COP cuando el código es nulo, vacío o está en blanco")
    void findByCodeOrDefaultUsesCopWhenBlank() {
        Currency cop = currency("COP", "Peso colombiano", "$");
        when(currencyRepository.findById("COP")).thenReturn(Optional.of(cop));

        assertEquals(cop, service.findByCodeOrDefault(null));
        assertEquals(cop, service.findByCodeOrDefault(""));
        assertEquals(cop, service.findByCodeOrDefault("   "));
    }

    @Test
    @DisplayName("findByCodeOrDefault usa el código recibido, normalizado, cuando viene informado")
    void findByCodeOrDefaultUsesGivenCode() {
        Currency usd = currency("USD", "Dólar estadounidense", "US$");
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(usd));

        assertEquals(usd, service.findByCodeOrDefault(" usd "));
        verify(currencyRepository, never()).findById("COP");
    }

    @Test
    @DisplayName("findByCodeOrDefault con un código informado que no existe lanza EntityNotFoundException")
    void findByCodeOrDefaultUnknownCode() {
        when(currencyRepository.findById("XYZ")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findByCodeOrDefault("xyz"));
    }

    @Test
    @DisplayName("CA-13 / CA-14 / CA-39 / RN-05 / RN-14: create guarda el código en mayúsculas y los textos recortados")
    void createNormalizesAndSaves() {
        when(currencyRepository.existsById("GBP")).thenReturn(false);
        when(currencyRepository.save(any(Currency.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Currency result = service.create(currency(" gbp ", "  Libra esterlina ", " £ "));

        assertEquals("GBP", result.getCode());
        assertEquals("Libra esterlina", result.getName());
        assertEquals("£", result.getSymbol());
        verify(currencyRepository).save(any(Currency.class));
    }

    @Test
    @DisplayName("CA-15 / RN-06: create con un código existente (otra capitalización) lanza ConflictException")
    void createDuplicateCode() {
        when(currencyRepository.existsById("USD")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(currency("usd", "Dólar", "$")));
        verify(currencyRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-16 / RN-05: create rechaza códigos que no son 3 letras A-Z (corto, largo, dígito, tilde, nulo)")
    void createInvalidCode() {
        for (String code : new String[]{"US", "USDD", "U1D", "ÑAB", "U D", "", null}) {
            assertThrows(ValidationException.class, () -> service.create(currency(code, "Nombre", "$")),
                    "debía rechazar " + code);
        }
        verifyNoInteractions(currencyRepository);
    }

    @Test
    @DisplayName("CA-16 / RN-14: create rechaza name o symbol vacíos o solo con espacios")
    void createBlankNameOrSymbol() {
        assertThrows(ValidationException.class, () -> service.create(currency("GBP", "   ", "£")));
        assertThrows(ValidationException.class, () -> service.create(currency("GBP", "Libra", " ")));
        assertThrows(ValidationException.class, () -> service.create(currency("GBP", null, "£")));
        verify(currencyRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-17 / CA-38 / RN-07: update cambia name y symbol y descarta el code de los cambios")
    void updateChangesOnlyNameAndSymbol() {
        Currency existing = currency("USD", "Dólar estadounidense", "US$");
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(existing));
        when(currencyRepository.save(existing)).thenReturn(existing);

        Currency result = service.update("usd", currency("EUR", " Dólar de EE. UU. ", " $ "));

        assertEquals("USD", result.getCode());
        assertEquals("Dólar de EE. UU.", result.getName());
        assertEquals("$", result.getSymbol());
    }

    @Test
    @DisplayName("CA-18: update de un código inexistente lanza EntityNotFoundException")
    void updateNotFound() {
        when(currencyRepository.findById("ZZZ")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.update("ZZZ", currency(null, "X", "X")));
        verify(currencyRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-16 / RN-14: update rechaza name o symbol en blanco")
    void updateBlankValues() {
        Currency existing = currency("USD", "Dólar", "$");
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(existing));

        assertThrows(ValidationException.class, () -> service.update("USD", currency(null, " ", "$")));
        assertThrows(ValidationException.class, () -> service.update("USD", currency(null, "Dólar", " ")));
        verify(currencyRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-19: delete de una moneda libre la elimina y fuerza el DELETE")
    void deleteFreeCurrency() {
        Currency existing = currency("GBP", "Libra esterlina", "£");
        when(currencyRepository.findById("GBP")).thenReturn(Optional.of(existing));
        when(userSettingsRepository.existsByCurrencyCode("GBP")).thenReturn(false);

        service.delete("gbp");

        verify(currencyRepository).delete(existing);
        verify(currencyRepository).flush();
    }

    @Test
    @DisplayName("CA-20 / RN-09: delete de una moneda en uso lanza ConflictException y no elimina")
    void deleteCurrencyInUse() {
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(currency("USD", "Dólar", "$")));
        when(userSettingsRepository.existsByCurrencyCode("USD")).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> service.delete("USD"));
        assertTrue(ex.getMessage().contains("USD"));
        verify(currencyRepository, never()).delete(any(Currency.class));
    }

    @Test
    @DisplayName("CA-21 / RN-10: delete de COP lanza ConflictException aunque nadie la use, sin consultar usos")
    void deleteDefaultCurrency() {
        when(currencyRepository.findById("COP")).thenReturn(Optional.of(currency("COP", "Peso colombiano", "$")));

        assertThrows(ConflictException.class, () -> service.delete("COP"));
        verifyNoInteractions(userSettingsRepository);
        verify(currencyRepository, never()).delete(any(Currency.class));
    }

    @Test
    @DisplayName("CA-18: delete de un código inexistente lanza EntityNotFoundException")
    void deleteNotFound() {
        when(currencyRepository.findById("ZZZ")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.delete("ZZZ"));
        verifyNoInteractions(userSettingsRepository);
    }

    @Test
    @DisplayName("CA-12: findByCode con un código mal formado no existe (EntityNotFoundException)")
    void findByCodeMalformed() {
        when(currencyRepository.findById("PESOS")).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findByCode("pesos"));
    }
}
