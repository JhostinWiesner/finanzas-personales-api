package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AcademicProgram;
import com.icesi.repository.IAcademicProgramRepository;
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
}
