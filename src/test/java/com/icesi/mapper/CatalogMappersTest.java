package com.icesi.mapper;

import com.icesi.dto.request.CurrencyRequest;
import com.icesi.dto.request.CurrencyUpdateRequest;
import com.icesi.dto.response.CurrencyResponse;
import com.icesi.model.Currency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("CA-14: mapeo del catálogo de monedas")
class CatalogMappersTest {

    @Test
    @DisplayName("CA-14: CurrencyMapper devuelve código, nombre y símbolo")
    void currency() {
        CurrencyResponse dto = Mappers.getMapper(CurrencyMapper.class)
                .entityToDto(Currency.builder().code("EUR").name("Euro").symbol("€").build());

        assertEquals(new CurrencyResponse("EUR", "Euro", "€"), dto);
    }

    @Test
    @DisplayName("CA-13: CurrencyMapper.dtoToEntity copia código, nombre y símbolo del request de creación")
    void currencyFromCreateRequest() {
        Currency entity = Mappers.getMapper(CurrencyMapper.class)
                .dtoToEntity(new CurrencyRequest("gbp", "Libra esterlina", "£"));

        assertEquals("gbp", entity.getCode());
        assertEquals("Libra esterlina", entity.getName());
        assertEquals("£", entity.getSymbol());
    }

    @Test
    @DisplayName("CA-38 / RN-07: el request de actualización no trae código y la entidad lo deja en null")
    void currencyFromUpdateRequest() {
        Currency entity = Mappers.getMapper(CurrencyMapper.class)
                .dtoToEntity(new CurrencyUpdateRequest("Euro", "€"));

        assertNull(entity.getCode());
        assertEquals("Euro", entity.getName());
        assertEquals("€", entity.getSymbol());
    }
}
