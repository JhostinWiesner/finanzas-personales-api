package com.icesi.mapper;

import com.icesi.dto.response.AcademicProgramResponse;
import com.icesi.dto.response.CurrencyResponse;
import com.icesi.model.AcademicProgram;
import com.icesi.model.Currency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("CA-14 / CA-15: mapeo de los catálogos públicos")
class CatalogMappersTest {

    @Test
    @DisplayName("CA-14: CurrencyMapper devuelve código, nombre y símbolo")
    void currency() {
        CurrencyResponse dto = Mappers.getMapper(CurrencyMapper.class)
                .entityToDto(Currency.builder().code("EUR").name("Euro").symbol("€").build());

        assertEquals(new CurrencyResponse("EUR", "Euro", "€"), dto);
    }

    @Test
    @DisplayName("CA-15: AcademicProgramMapper devuelve id y nombre")
    void academicProgram() {
        AcademicProgramResponse dto = Mappers.getMapper(AcademicProgramMapper.class)
                .entityToDto(AcademicProgram.builder().id(3L).name("Ingeniería Industrial").build());

        assertEquals(new AcademicProgramResponse(3L, "Ingeniería Industrial"), dto);
    }
}
