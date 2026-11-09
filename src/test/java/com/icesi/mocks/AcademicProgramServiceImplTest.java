package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AcademicProgram;
import com.icesi.repository.IAcademicProgramRepository;
import com.icesi.repository.IUserSettingsRepository;
import com.icesi.service.impl.AcademicProgramServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para AcademicProgramServiceImpl")
class AcademicProgramServiceImplTest {

    @Mock
    private IAcademicProgramRepository academicProgramRepository;
    @Mock
    private IUserSettingsRepository userSettingsRepository;

    @InjectMocks
    private AcademicProgramServiceImpl service;

    @Test
    @DisplayName("findAll retorna los programas ordenados por nombre")
    void testFindAll() {
        AcademicProgram program = AcademicProgram.builder().id(1L).name("Economía").build();
        when(academicProgramRepository.findAll(Sort.by("name"))).thenReturn(List.of(program));

        List<AcademicProgram> result = service.findAll();

        assertEquals(1, result.size());
        assertEquals("Economía", result.get(0).getName());
    }

    @Test
    @DisplayName("findById retorna el programa existente")
    void testFindByIdSuccess() {
        AcademicProgram program = AcademicProgram.builder().id(1L).name("Economía").build();
        when(academicProgramRepository.findById(1L)).thenReturn(Optional.of(program));

        assertEquals(program, service.findById(1L));
    }

    @Test
    @DisplayName("findById lanza EntityNotFoundException si no existe")
    void testFindByIdNotFound() {
        when(academicProgramRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findById(99L));
    }

    @Test
    @DisplayName("findById lanza ValidationException si el id es nulo")
    void testFindByIdNull() {
        assertThrows(ValidationException.class, () -> service.findById(null));
        verifyNoInteractions(academicProgramRepository);
    }

    private AcademicProgram program(Long id, String name) {
        return AcademicProgram.builder().id(id).name(name).build();
    }

    @Test
    @DisplayName("CA-27 / CA-39 / RN-14: create guarda el nombre recortado")
    void createTrimsAndSaves() {
        when(academicProgramRepository.existsByNameIgnoreCase("Derecho")).thenReturn(false);
        when(academicProgramRepository.save(any(AcademicProgram.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AcademicProgram result = service.create(program(null, "  Derecho "));

        assertEquals("Derecho", result.getName());
        verify(academicProgramRepository).save(any(AcademicProgram.class));
    }

    @Test
    @DisplayName("CA-28 / RN-11: create con un nombre repetido (otra capitalización) lanza ConflictException")
    void createDuplicateName() {
        when(academicProgramRepository.existsByNameIgnoreCase("ingeniería de sistemas")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(program(null, "ingeniería de sistemas")));
        verify(academicProgramRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-29 / RN-14: create y update rechazan un nombre vacío, en blanco o nulo")
    void blankNameIsRejected() {
        assertThrows(ValidationException.class, () -> service.create(program(null, "   ")));
        assertThrows(ValidationException.class, () -> service.create(program(null, null)));
        when(academicProgramRepository.findById(1L)).thenReturn(Optional.of(program(1L, "Economía")));
        assertThrows(ValidationException.class, () -> service.update(1L, program(null, " ")));
        verify(academicProgramRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-30: update renombra el programa con un nombre libre")
    void updateRenames() {
        AcademicProgram existing = program(1L, "Economía");
        when(academicProgramRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(academicProgramRepository.existsByNameIgnoreCaseAndIdNot("Economía y Finanzas", 1L)).thenReturn(false);
        when(academicProgramRepository.save(existing)).thenReturn(existing);

        AcademicProgram result = service.update(1L, program(null, " Economía y Finanzas "));

        assertEquals("Economía y Finanzas", result.getName());
    }

    @Test
    @DisplayName("CA-31 / RN-11: update con su mismo nombre (otra capitalización) no choca consigo mismo")
    void updateSameNameDifferentCase() {
        AcademicProgram existing = program(1L, "Economía");
        when(academicProgramRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(academicProgramRepository.existsByNameIgnoreCaseAndIdNot("ECONOMÍA", 1L)).thenReturn(false);
        when(academicProgramRepository.save(existing)).thenReturn(existing);

        assertEquals("ECONOMÍA", service.update(1L, program(null, "ECONOMÍA")).getName());
    }

    @Test
    @DisplayName("CA-32 / RN-11: update con el nombre de otro programa lanza ConflictException")
    void updateNameOfAnotherProgram() {
        when(academicProgramRepository.findById(1L)).thenReturn(Optional.of(program(1L, "Economía")));
        when(academicProgramRepository.existsByNameIgnoreCaseAndIdNot("Derecho", 1L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(1L, program(null, "Derecho")));
        verify(academicProgramRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-33: update y delete de un id inexistente lanzan EntityNotFoundException")
    void updateAndDeleteNotFound() {
        when(academicProgramRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.update(99L, program(null, "Nuevo")));
        assertThrows(EntityNotFoundException.class, () -> service.delete(99L));
        verifyNoInteractions(userSettingsRepository);
        verify(academicProgramRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-34: delete de un programa sin usuarios asignados lo elimina y fuerza el DELETE")
    void deleteFreeProgram() {
        AcademicProgram existing = program(1L, "Economía");
        when(academicProgramRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userSettingsRepository.existsByAcademicProgramId(1L)).thenReturn(false);

        service.delete(1L);

        verify(academicProgramRepository).delete(existing);
        verify(academicProgramRepository).flush();
    }

    @Test
    @DisplayName("CA-35 / RN-12: delete de un programa asignado a un usuario lanza ConflictException y no elimina")
    void deleteAssignedProgram() {
        when(academicProgramRepository.findById(1L)).thenReturn(Optional.of(program(1L, "Economía")));
        when(userSettingsRepository.existsByAcademicProgramId(1L)).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> service.delete(1L));
        assertTrue(ex.getMessage().contains("Economía"));
        verify(academicProgramRepository, never()).delete(any(AcademicProgram.class));
    }
}
