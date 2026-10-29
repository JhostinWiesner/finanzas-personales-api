package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Currency;
import com.icesi.repository.ICurrencyRepository;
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
}
