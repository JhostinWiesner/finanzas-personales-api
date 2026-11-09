package com.icesi.mapper;

import com.icesi.dto.request.AcademicProgramRequest;
import com.icesi.dto.response.AcademicProgramResponse;
import com.icesi.model.AcademicProgram;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface AcademicProgramMapper {

    AcademicProgramResponse entityToDto(AcademicProgram entity);

    @Mapping(target = "id", ignore = true)
    AcademicProgram dtoToEntity(AcademicProgramRequest dto);
}
