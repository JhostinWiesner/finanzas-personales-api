package com.icesi.mapper;

import com.icesi.dto.request.PlanContributionRequest;
import com.icesi.dto.response.PlanContributionResponse;
import com.icesi.model.PlanContribution;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PlanContributionMapper {
    @Mapping(target = "planId", source = "planParticipant.plan.id")
    @Mapping(target = "participantId", source = "planParticipant.id")
    @Mapping(target = "participantName", source = "planParticipant.accessAccount.fullName")
    @Mapping(target = "status",
        expression = "java(entity.getStatus() == null ? null : entity.getStatus().toString())")
    PlanContributionResponse
    entityToDto(PlanContribution entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "planParticipant", ignore = true)
    @Mapping(target = "financialAccount", ignore = true)
    @Mapping(target = "status", ignore = true)
    PlanContribution dtoToEntity(PlanContributionRequest dto);
}
