package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.FinancialAccountType;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IFinancialAccountTypeRepository;
import com.icesi.service.impl.FinancialAccountTypeServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para FinancialAccountTypeServiceImpl")
class FinancialAccountTypeServiceImplTest {

    @Mock
    private IFinancialAccountTypeRepository typeRepository;
    @Mock
    private IFinancialAccountRepository accountRepository;

    @InjectMocks
    private FinancialAccountTypeServiceImpl service;

    private FinancialAccountType type(Long id, String name) {
        return FinancialAccountType.builder().id(id).name(name).build();
    }

    @Test
    @DisplayName("CA-01: findAll devuelve el catálogo ordenado por nombre")
    void findAllSortedByName() {
        List<FinancialAccountType> catalog = List.of(type(1L, "Efectivo"), type(2L, "Cuenta Bancaria"));
        when(typeRepository.findAll(Sort.by("name"))).thenReturn(catalog);

        assertEquals(catalog, service.findAll());
    }

    @Test
    @DisplayName("CA-03: findById inexistente lanza EntityNotFoundException")
    void findByIdNotFound() {
        when(typeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findById(99L));
    }

    @Test
    @DisplayName("CA-06: create recorta el nombre y guarda")
    void createTrimsAndSaves() {
        when(typeRepository.existsByNameIgnoreCase("Cripto")).thenReturn(false);
        when(typeRepository.save(any(FinancialAccountType.class))).thenAnswer(i -> i.getArgument(0));

        FinancialAccountType result = service.create(type(null, "  Cripto  "));

        assertEquals("Cripto", result.getName());
        verify(typeRepository).save(result);
    }

    @Test
    @DisplayName("CA-08 / RN-23: create con nombre repetido (otra capitalización) lanza ConflictException y no guarda")
    void createDuplicateName() {
        when(typeRepository.existsByNameIgnoreCase("efectivo")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(type(null, "efectivo")));
        verify(typeRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-09: update válido cambia el nombre")
    void updateChangesName() {
        FinancialAccountType existing = type(1L, "Viejo");
        when(typeRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(typeRepository.existsByNameIgnoreCaseAndIdNot("Nuevo", 1L)).thenReturn(false);
        when(typeRepository.save(existing)).thenReturn(existing);

        FinancialAccountType result = service.update(1L, type(null, " Nuevo "));

        assertEquals("Nuevo", result.getName());
    }

    @Test
    @DisplayName("CA-08: update con el nombre de otro tipo lanza ConflictException")
    void updateWithOtherTypeName() {
        when(typeRepository.findById(1L)).thenReturn(Optional.of(type(1L, "Viejo")));
        when(typeRepository.existsByNameIgnoreCaseAndIdNot("Efectivo", 1L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(1L, type(null, "Efectivo")));
        verify(typeRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN-04: update con su propio nombre no falla (usa IdNot)")
    void updateWithOwnName() {
        FinancialAccountType existing = type(1L, "Efectivo");
        when(typeRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(typeRepository.existsByNameIgnoreCaseAndIdNot("efectivo", 1L)).thenReturn(false);
        when(typeRepository.save(existing)).thenReturn(existing);

        FinancialAccountType result = service.update(1L, type(null, "efectivo"));

        assertEquals("efectivo", result.getName());
    }

    @Test
    @DisplayName("CA-12: update inexistente lanza EntityNotFoundException")
    void updateNotFound() {
        when(typeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.update(99L, type(null, "Nuevo")));
        verify(typeRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-10: delete sin cuentas asociadas borra el tipo")
    void deleteWithoutAccounts() {
        FinancialAccountType existing = type(1L, "Sin cuentas");
        when(typeRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(accountRepository.existsByFinancialAccountType_Id(1L)).thenReturn(false);

        service.delete(1L);

        verify(typeRepository).delete(existing);
    }

    @Test
    @DisplayName("CA-11 / RN-05: delete con cuentas asociadas lanza ConflictException y no borra")
    void deleteWithAccounts() {
        when(typeRepository.findById(1L)).thenReturn(Optional.of(type(1L, "Con cuentas")));
        when(accountRepository.existsByFinancialAccountType_Id(1L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(1L));
        verify(typeRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-12: delete inexistente lanza EntityNotFoundException")
    void deleteNotFound() {
        when(typeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.delete(99L));
        verify(typeRepository, never()).delete(any());
    }
}
