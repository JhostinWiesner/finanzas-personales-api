package com.icesi.controller.rest;

import com.icesi.dto.response.AcademicProgramResponse;
import com.icesi.dto.response.CurrencyResponse;
import com.icesi.mapper.AcademicProgramMapper;
import com.icesi.mapper.CurrencyMapper;
import com.icesi.service.IAcademicProgramService;
import com.icesi.service.ICurrencyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Catálogos de solo lectura que el formulario de registro necesita antes de iniciar sesión. */
@Tag(name = "Catálogos públicos", description = "Monedas y programas académicos; lectura sin token")
@RestController
@RequestMapping("/rest/public")
@RequiredArgsConstructor
public class PublicCatalogRestController {

    private final ICurrencyService currencyService;
    private final IAcademicProgramService academicProgramService;
    private final CurrencyMapper currencyMapper;
    private final AcademicProgramMapper academicProgramMapper;

    @Operation(summary = "Listar las monedas")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Monedas ordenadas por código")
    })
    @GetMapping("/currencies")
    public ResponseEntity<List<CurrencyResponse>> findCurrencies() {
        return ResponseEntity.ok(currencyService.findAll().stream().map(currencyMapper::entityToDto).toList());
    }

    @Operation(summary = "Consultar una moneda por su código")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Moneda encontrada (el código se acepta en minúsculas)"),
            @ApiResponse(responseCode = "404", description = "No existe una moneda con ese código")
    })
    @GetMapping("/currencies/{code}")
    public ResponseEntity<CurrencyResponse> findCurrencyByCode(@PathVariable String code) {
        return ResponseEntity.ok(currencyMapper.entityToDto(currencyService.findByCode(code)));
    }

    @Operation(summary = "Listar los programas académicos")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Programas ordenados por nombre")
    })
    @GetMapping("/academic-programs")
    public ResponseEntity<List<AcademicProgramResponse>> findAcademicPrograms() {
        return ResponseEntity.ok(
                academicProgramService.findAll().stream().map(academicProgramMapper::entityToDto).toList());
    }

    @Operation(summary = "Consultar un programa académico por su id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Programa encontrado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "404", description = "No existe el programa académico")
    })
    @GetMapping("/academic-programs/{id}")
    public ResponseEntity<AcademicProgramResponse> findAcademicProgramById(@PathVariable Long id) {
        return ResponseEntity.ok(academicProgramMapper.entityToDto(academicProgramService.findById(id)));
    }
}
