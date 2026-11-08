package com.icesi.mapper;

import com.icesi.dto.response.CurrencyResponse;
import com.icesi.model.Currency;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CurrencyMapper {

    CurrencyResponse entityToDto(Currency entity);
}
