package com.icesi.controller.rest;

import com.icesi.dto.request.CurrencyRequest;
import com.icesi.dto.request.CurrencyUpdateRequest;
import com.icesi.dto.response.CurrencyResponse;
import com.icesi.mapper.CurrencyMapper;
import com.icesi.service.ICurrencyService;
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

/** Escritura del catálogo de monedas (solo ADMIN). La lectura es pública en {@code /rest/public/currencies}. */
@Tag(name = "Monedas", description = "Escritura del catálogo de monedas (solo ADMIN); la lectura es pública")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/rest/currencies")
@RequiredArgsConstructor
public class CurrencyRestController {

    private final ICurrencyService service;
    private final CurrencyMapper mapper;

    @Operation(summary = "Crear una moneda (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Moneda creada; el código se guarda en mayúsculas", content = @Content(schema = @Schema(implementation = CurrencyResponse.class))),
            @ApiResponse(responseCode = "400", description = "Código que no son 3 letras A-Z, o nombre o símbolo vacíos o demasiado largos"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "409", description = "Ya existe una moneda con ese código")
    })
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CurrencyResponse> create(@Valid @RequestBody CurrencyRequest request) {
        CurrencyResponse response = mapper.entityToDto(service.create(mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{code}")
                .buildAndExpand(response.code()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar el nombre y el símbolo de una moneda (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Moneda actualizada; el código no cambia"),
            @ApiResponse(responseCode = "400", description = "Nombre o símbolo vacíos o demasiado largos"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe la moneda")
    })
    @PutMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CurrencyResponse> update(@PathVariable String code,
                                                   @Valid @RequestBody CurrencyUpdateRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(code, mapper.dtoToEntity(request))));
    }

    @Operation(summary = "Eliminar una moneda sin uso y distinta de COP (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Moneda eliminada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe la moneda"),
            @ApiResponse(responseCode = "409", description = "Es COP (moneda por defecto) o está en uso por algún usuario")
    })
    @DeleteMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable String code) {
        service.delete(code);
        return ResponseEntity.noContent().build();
    }
}
