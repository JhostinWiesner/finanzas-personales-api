package com.icesi.mapper;

import com.icesi.dto.request.SavingsPlanRequest;
import com.icesi.dto.response.SavingsPlanResponse;
import com.icesi.model.SavingsPlan;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SavingsPlanMapper {
    @Mapping(target = "ownerName", source = "owner.fullName")
    @Mapping(target = "shared",
        expression = "java(entity.getShared() == null ? null : entity.getShared().toString())")
    @Mapping(target = "status",
        expression = "java(entity.getStatus() == null ? null : entity.getStatus().toString())")
    SavingsPlanResponse
    entityToDto(SavingsPlan entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "owner", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "shared",
        expression = "java(dto.shared() == null || dto.shared().isEmpty() ? null : dto.shared().charAt(0))")
    SavingsPlan
    dtoToEntity(SavingsPlanRequest dto);
}
