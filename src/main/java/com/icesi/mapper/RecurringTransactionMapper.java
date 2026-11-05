package com.icesi.mapper;

import com.icesi.dto.request.RecurringTransactionRequest;
import com.icesi.dto.request.RecurringTransactionUpdateRequest;
import com.icesi.dto.response.RecurringTransactionResponse;
import com.icesi.model.RecurringTransaction;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RecurringTransactionMapper {

    @Mapping(target = "financialAccountId", source = "financialAccount.id")
    @Mapping(target = "financialAccountName", source = "financialAccount.name")
    @Mapping(target = "categoryId", source = "category.id")
    @Mapping(target = "categoryName", source = "category.name")
    @Mapping(target = "categoryType", source = "category.type")
    RecurringTransactionResponse entityToDto(RecurringTransaction recurring);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "financialAccount", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "transactions", ignore = true)
    RecurringTransaction dtoToEntity(RecurringTransactionRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "financialAccount", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "transactions", ignore = true)
    RecurringTransaction dtoToEntity(RecurringTransactionUpdateRequest request);
}
