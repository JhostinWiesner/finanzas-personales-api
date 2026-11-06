package com.icesi.mapper;

import com.icesi.dto.request.DebtPaymentRequest;
import com.icesi.dto.response.DebtPaymentResponse;
import com.icesi.model.DebtPayment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DebtPaymentMapper {
    @Mapping(target = "debtId", source = "debt.id")
    DebtPaymentResponse entityToDto(DebtPayment entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "debt", ignore = true)
    DebtPayment dtoToEntity(DebtPaymentRequest dto);
}
