package com.icesi.controller.rest;

import com.icesi.dto.request.CurrencyRequest;
import com.icesi.dto.request.CurrencyUpdateRequest;
import com.icesi.dto.response.CurrencyResponse;
import com.icesi.mapper.CurrencyMapper;
import com.icesi.service.ICurrencyService;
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

/** Escritura del catálogo de monedas (solo ADMIN). La lectura es pública en {@code /rest/public/currencies}. */
@RestController
@RequestMapping("/rest/currencies")
@RequiredArgsConstructor
public class CurrencyRestController {

    private final ICurrencyService service;
    private final CurrencyMapper mapper;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CurrencyResponse> create(@Valid @RequestBody CurrencyRequest request) {
        CurrencyResponse response = mapper.entityToDto(service.create(mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{code}")
                .buildAndExpand(response.code()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CurrencyResponse> update(@PathVariable String code,
                                                   @Valid @RequestBody CurrencyUpdateRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(code, mapper.dtoToEntity(request))));
    }

    @DeleteMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable String code) {
        service.delete(code);
        return ResponseEntity.noContent().build();
    }
}
