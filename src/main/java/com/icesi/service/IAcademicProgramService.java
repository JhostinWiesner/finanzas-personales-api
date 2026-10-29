package com.icesi.service;

import com.icesi.model.AcademicProgram;

import java.util.List;

public interface IAcademicProgramService {

    List<AcademicProgram> findAll();

    AcademicProgram findById(Long id);
}
