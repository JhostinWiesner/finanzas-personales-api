package com.icesi.mapper;

import com.icesi.dto.response.AccountBalanceResponse;
import com.icesi.dto.response.ConsolidatedBalanceResponse;
import com.icesi.service.result.AccountBalance;
import com.icesi.service.result.ConsolidatedBalance;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BalanceMapper {

    AccountBalanceResponse toResponse(AccountBalance balance);

    ConsolidatedBalanceResponse toResponse(ConsolidatedBalance consolidated);
}
