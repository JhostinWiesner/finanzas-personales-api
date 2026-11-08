package com.icesi.mapper;

import com.icesi.dto.request.CategoryRequest;
import com.icesi.dto.request.CategoryUpdateRequest;
import com.icesi.dto.response.CategoryResponse;
import com.icesi.model.Category;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CategoryMapper {

    @Mapping(target = "global", expression = "java(category.getAccessAccount() == null)")
    CategoryResponse entityToDto(Category category);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "transactions", ignore = true)
    @Mapping(target = "recurringTransactions", ignore = true)
    @Mapping(target = "budgets", ignore = true)
    Category dtoToEntity(CategoryRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "transactions", ignore = true)
    @Mapping(target = "recurringTransactions", ignore = true)
    @Mapping(target = "budgets", ignore = true)
    Category dtoToEntity(CategoryUpdateRequest request);
}
