package com.icesi.mapper;

import com.icesi.dto.request.FinancialAccountRequest;
import com.icesi.dto.request.FinancialAccountUpdateRequest;
import com.icesi.dto.response.FinancialAccountResponse;
import com.icesi.model.FinancialAccount;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface FinancialAccountMapper {

    @Mapping(target = "accountTypeId", source = "financialAccountType.id")
    @Mapping(target = "accountTypeName", source = "financialAccountType.name")
    FinancialAccountResponse entityToDto(FinancialAccount account);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "financialAccountType", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "transactions", ignore = true)
    @Mapping(target = "recurringTransactions", ignore = true)
    @Mapping(target = "planContributions", ignore = true)
    FinancialAccount dtoToEntity(FinancialAccountRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accessAccount", ignore = true)
    @Mapping(target = "financialAccountType", ignore = true)
    @Mapping(target = "initialBalance", ignore = true)
    @Mapping(target = "transactions", ignore = true)
    @Mapping(target = "recurringTransactions", ignore = true)
    @Mapping(target = "planContributions", ignore = true)
    FinancialAccount dtoToEntity(FinancialAccountUpdateRequest request);
}
