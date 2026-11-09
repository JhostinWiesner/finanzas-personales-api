package com.icesi.controller.rest;

import com.icesi.dto.request.AcademicProgramRequest;
import com.icesi.dto.response.AcademicProgramResponse;
import com.icesi.mapper.AcademicProgramMapper;
import com.icesi.service.IAcademicProgramService;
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
@RestController
@RequestMapping("/rest/academic-programs")
@RequiredArgsConstructor
public class AcademicProgramRestController {

    private final IAcademicProgramService service;
    private final AcademicProgramMapper mapper;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicProgramResponse> create(@Valid @RequestBody AcademicProgramRequest request) {
        AcademicProgramResponse response = mapper.entityToDto(service.create(mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AcademicProgramResponse> update(@PathVariable Long id,
                                                          @Valid @RequestBody AcademicProgramRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(id, mapper.dtoToEntity(request))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
