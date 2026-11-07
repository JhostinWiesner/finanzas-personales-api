package com.icesi.mapper;

import com.icesi.dto.request.PlanParticipantRequest;
import com.icesi.dto.response.PlanParticipantResponse;
import com.icesi.model.PlanParticipant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PlanParticipantMapper {
    @Mapping(target = "planId", source = "plan.id")
    @Mapping(target = "participantName", source = "accessAccount.fullName")
    PlanParticipantResponse entityToDto(PlanParticipant entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "plan", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "contributions", ignore = true)
    PlanParticipant dtoToEntity(PlanParticipantRequest dto);
}
