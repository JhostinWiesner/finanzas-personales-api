package com.icesi.mapper;

import com.icesi.dto.request.BudgetRequest;
import com.icesi.dto.request.BudgetUpdateRequest;
import com.icesi.dto.response.BudgetResponse;
import com.icesi.model.Budget;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BudgetMapper {

    @Mapping(target = "categoryId", source = "category.id")
    @Mapping(target = "categoryName", source = "category.name")
    BudgetResponse entityToDto(Budget budget);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "category", ignore = true)
    Budget dtoToEntity(BudgetRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "month", ignore = true)
    @Mapping(target = "year", ignore = true)
    Budget dtoToEntity(BudgetUpdateRequest request);
}
