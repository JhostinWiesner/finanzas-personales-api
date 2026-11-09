package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AcademicProgram;
import com.icesi.repository.IAcademicProgramRepository;
import com.icesi.repository.IUserSettingsRepository;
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
    private final IUserSettingsRepository userSettingsRepository;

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

    @Override
    @Transactional
    public AcademicProgram create(AcademicProgram program) {
        String name = requireName(program.getName());
        if (academicProgramRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Ya existe un programa académico con el nombre " + name + ".");
        }
        return academicProgramRepository.save(AcademicProgram.builder().name(name).build());
    }

    @Override
    @Transactional
    public AcademicProgram update(Long id, AcademicProgram changes) {
        AcademicProgram program = findById(id);
        String name = requireName(changes.getName());
        if (academicProgramRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Ya existe un programa académico con el nombre " + name + ".");
        }
        program.setName(name);
        return academicProgramRepository.save(program);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        AcademicProgram program = findById(id);
        if (userSettingsRepository.existsByAcademicProgramId(id)) {
            throw new ConflictException("No se puede eliminar el programa académico " + program.getName()
                    + " porque está asignado a al menos un usuario.");
        }
        academicProgramRepository.delete(program);
        // Fuerza el DELETE aquí: una carrera con la FK de user_settings sale como 409 y no al confirmar la transacción.
        academicProgramRepository.flush();
    }

    private String requireName(String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) {
            throw new ValidationException("El nombre del programa académico es obligatorio.");
        }
        return clean;
    }
}
