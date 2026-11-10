package com.icesi.mapper;

import com.icesi.dto.request.DebtRequest;
import com.icesi.dto.response.DebtResponse;
import com.icesi.model.Debt;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DebtMapper {
    @Mapping(target = "type", expression = "java(entity.getType() == null ? null : entity.getType().toString())")
    @Mapping(target = "status", expression = "java(entity.getStatus() == null ? null : entity.getStatus().toString())")
    DebtResponse entityToDto(Debt entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "payments", ignore = true)
    @Mapping(target = "type", expression = "java(dto.type() == null || dto.type().isEmpty() ? null : dto.type().charAt(0))")
    Debt dtoToEntity(DebtRequest dto);
}
