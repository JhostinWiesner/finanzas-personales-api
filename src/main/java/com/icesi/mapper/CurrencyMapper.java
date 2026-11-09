package com.icesi.mapper;

import com.icesi.dto.request.CurrencyRequest;
import com.icesi.dto.request.CurrencyUpdateRequest;
import com.icesi.dto.response.CurrencyResponse;
import com.icesi.model.Currency;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CurrencyMapper {

    CurrencyResponse entityToDto(Currency entity);

    Currency dtoToEntity(CurrencyRequest dto);

    @Mapping(target = "code", ignore = true)
    Currency dtoToEntity(CurrencyUpdateRequest dto);
}
