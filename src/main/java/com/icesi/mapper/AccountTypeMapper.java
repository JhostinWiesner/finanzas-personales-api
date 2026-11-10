package com.icesi.mapper;

import com.icesi.dto.request.AccountTypeRequest;
import com.icesi.dto.response.AccountTypeResponse;
import com.icesi.model.FinancialAccountType;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AccountTypeMapper {

    AccountTypeResponse entityToDto(FinancialAccountType type);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "financialAccounts", ignore = true)
    FinancialAccountType dtoToEntity(AccountTypeRequest request);
}
