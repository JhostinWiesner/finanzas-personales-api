package com.icesi.mapper;

import com.icesi.dto.request.RegisterRequest;
import com.icesi.dto.response.ProfileResponse;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Mapper(componentModel = "spring")
public interface ProfileMapper {

    @Mapping(target = "academicProgramId", source = "userSettings.academicProgram.id")
    @Mapping(target = "academicProgramName", source = "userSettings.academicProgram.name")
    @Mapping(target = "currencyCode", source = "userSettings.currency.code")
    @Mapping(target = "currencyName", source = "userSettings.currency.name")
    @Mapping(target = "currencySymbol", source = "userSettings.currency.symbol")
    ProfileResponse entityToDto(AccessAccount entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "photo", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "registrationDate", ignore = true)
    @Mapping(target = "userSettings", ignore = true)
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "financialAccounts", ignore = true)
    @Mapping(target = "categories", ignore = true)
    @Mapping(target = "budgets", ignore = true)
    @Mapping(target = "debts", ignore = true)
    @Mapping(target = "ownedSavingsPlans", ignore = true)
    @Mapping(target = "planParticipations", ignore = true)
    AccessAccount dtoToEntity(RegisterRequest dto);

    default List<String> roleNames(Set<Role> roles) {
        if (roles == null) {
            return List.of();
        }
        return roles.stream().map(Role::getName).sorted(Comparator.nullsLast(Comparator.naturalOrder())).toList();
    }
}
