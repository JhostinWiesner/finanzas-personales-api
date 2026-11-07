package com.icesi.mapper;

import com.icesi.dto.request.ConfirmRecurringRequest;
import com.icesi.dto.request.TransactionRequest;
import com.icesi.dto.response.TransactionResponse;
import com.icesi.model.Transaction;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TransactionMapper {

    @Mapping(target = "financialAccountId", source = "financialAccount.id")
    @Mapping(target = "financialAccountName", source = "financialAccount.name")
    @Mapping(target = "categoryId", source = "category.id")
    @Mapping(target = "categoryName", source = "category.name")
    @Mapping(target = "categoryType", source = "category.type")
    @Mapping(target = "recurringTransactionId", source = "recurringTransaction.id")
    TransactionResponse entityToDto(Transaction transaction);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "financialAccount", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "recurringTransaction", ignore = true)
    Transaction dtoToEntity(TransactionRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "financialAccount", ignore = true)
    @Mapping(target = "category", ignore = true)
    @Mapping(target = "recurringTransaction", ignore = true)
    Transaction dtoToEntity(ConfirmRecurringRequest request);
}
