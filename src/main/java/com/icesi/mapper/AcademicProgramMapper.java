package com.icesi.mapper;

import com.icesi.dto.response.AcademicProgramResponse;
import com.icesi.model.AcademicProgram;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AcademicProgramMapper {

    AcademicProgramResponse entityToDto(AcademicProgram entity);
}
