package com.icesi.controller.rest;

import com.icesi.dto.response.AcademicProgramResponse;
import com.icesi.dto.response.CurrencyResponse;
import com.icesi.mapper.AcademicProgramMapper;
import com.icesi.mapper.CurrencyMapper;
import com.icesi.service.IAcademicProgramService;
import com.icesi.service.ICurrencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Catálogos de solo lectura que el formulario de registro necesita antes de iniciar sesión. */
@RestController
@RequestMapping("/rest/public")
@RequiredArgsConstructor
public class PublicCatalogRestController {

    private final ICurrencyService currencyService;
    private final IAcademicProgramService academicProgramService;
    private final CurrencyMapper currencyMapper;
    private final AcademicProgramMapper academicProgramMapper;

    @GetMapping("/currencies")
    public ResponseEntity<List<CurrencyResponse>> findCurrencies() {
        return ResponseEntity.ok(currencyService.findAll().stream().map(currencyMapper::entityToDto).toList());
    }

    @GetMapping("/currencies/{code}")
    public ResponseEntity<CurrencyResponse> findCurrencyByCode(@PathVariable String code) {
        return ResponseEntity.ok(currencyMapper.entityToDto(currencyService.findByCode(code)));
    }

    @GetMapping("/academic-programs")
    public ResponseEntity<List<AcademicProgramResponse>> findAcademicPrograms() {
        return ResponseEntity.ok(
                academicProgramService.findAll().stream().map(academicProgramMapper::entityToDto).toList());
    }

    @GetMapping("/academic-programs/{id}")
    public ResponseEntity<AcademicProgramResponse> findAcademicProgramById(@PathVariable Long id) {
        return ResponseEntity.ok(academicProgramMapper.entityToDto(academicProgramService.findById(id)));
    }
}
