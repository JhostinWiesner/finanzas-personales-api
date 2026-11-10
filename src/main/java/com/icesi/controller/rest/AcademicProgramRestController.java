package com.icesi.controller.rest;

import com.icesi.dto.request.AcademicProgramRequest;
import com.icesi.dto.response.AcademicProgramResponse;
import com.icesi.mapper.AcademicProgramMapper;
import com.icesi.service.IAcademicProgramService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Escritura del catálogo de programas académicos (solo ADMIN). La lectura es pública en {@code /rest/public}. */
@Tag(name = "Programas académicos", description = "Escritura del catálogo de programas académicos (solo ADMIN); la lectura es pública")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/rest/academic-programs")
@RequiredArgsConstructor
public class AcademicProgramRestController {

    private final IAcademicProgramService service;
    private final AcademicProgramMapper mapper;

    @Operation(summary = "Crear un programa académico (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Programa creado", content = @Content(schema = @Schema(implementation = AcademicProgramResponse.class))),
            @ApiResponse(responseCode = "400", description = "Nombre vacío o de más de 100 caracteres"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "409", description = "Ya existe un programa con ese nombre (sin distinguir mayúsculas)")
    })
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicProgramResponse> create(@Valid @RequestBody AcademicProgramRequest request) {
        AcademicProgramResponse response = mapper.entityToDto(service.create(mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Renombrar un programa académico (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Programa renombrado"),
            @ApiResponse(responseCode = "400", description = "Nombre inválido o id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe el programa académico"),
            @ApiResponse(responseCode = "409", description = "Ya existe otro programa con ese nombre")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicProgramResponse> update(@PathVariable Long id,
                                                          @Valid @RequestBody AcademicProgramRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(id, mapper.dtoToEntity(request))));
    }

    @Operation(summary = "Eliminar un programa sin usuarios asignados (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Programa eliminado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe el programa académico"),
            @ApiResponse(responseCode = "409", description = "Está asignado a al menos un usuario")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
