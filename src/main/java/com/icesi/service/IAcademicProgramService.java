package com.icesi.service;

import com.icesi.model.AcademicProgram;

import java.util.List;

public interface IAcademicProgramService {

    List<AcademicProgram> findAll();

    AcademicProgram findById(Long id);

    /** Crea un programa; el nombre es único sin distinguir mayúsculas. */
    AcademicProgram create(AcademicProgram program);

    /** Renombra un programa; no choca consigo mismo, pero sí con el nombre de otro. */
    AcademicProgram update(Long id, AcademicProgram changes);

    /** Elimina un programa que ningún usuario tenga asignado. */
    void delete(Long id);
}
