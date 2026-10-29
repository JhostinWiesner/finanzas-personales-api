package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AcademicProgram;
import com.icesi.repository.IAcademicProgramRepository;
import com.icesi.service.IAcademicProgramService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AcademicProgramServiceImpl implements IAcademicProgramService {

    private final IAcademicProgramRepository academicProgramRepository;

    @Override
    public List<AcademicProgram> findAll() {
        return academicProgramRepository.findAll(Sort.by("name"));
    }

    @Override
    public AcademicProgram findById(Long id) {
        if (id == null) {
            throw new ValidationException("El ID del programa académico no puede ser nulo.");
        }
        return academicProgramRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Programa académico con ID " + id + " no encontrado."));
    }
}
