package com.icesi.controller.rest;

import com.icesi.dto.request.AccountTypeRequest;
import com.icesi.dto.response.AccountTypeResponse;
import com.icesi.mapper.AccountTypeMapper;
import com.icesi.service.IFinancialAccountTypeService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@Tag(name = "Tipos de cuenta", description = "Catálogo de tipos de cuenta financiera; lectura con FINANCE_READ o CATALOG_ADMIN y escritura solo ADMIN")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/rest/account-types")
@RequiredArgsConstructor
public class AccountTypeRestController {

    private final IFinancialAccountTypeService service;
    private final AccountTypeMapper mapper;

    @Operation(summary = "Listar los tipos de cuenta")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tipos de cuenta del catálogo"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin FINANCE_READ ni CATALOG_ADMIN")
    })
    @GetMapping
    @PreAuthorize("hasAnyAuthority('FINANCE_READ', 'CATALOG_ADMIN')")
    public ResponseEntity<List<AccountTypeResponse>> findAll() {
        return ResponseEntity.ok(service.findAll().stream().map(mapper::entityToDto).toList());
    }

    @Operation(summary = "Consultar un tipo de cuenta")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tipo de cuenta encontrado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin FINANCE_READ ni CATALOG_ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe el tipo de cuenta")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('FINANCE_READ', 'CATALOG_ADMIN')")
    public ResponseEntity<AccountTypeResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(id)));
    }

    @Operation(summary = "Crear un tipo de cuenta (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Tipo de cuenta creado", content = @Content(schema = @Schema(implementation = AccountTypeResponse.class))),
            @ApiResponse(responseCode = "400", description = "Nombre vacío o de más de 50 caracteres"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "409", description = "Ya existe un tipo con ese nombre (sin distinguir mayúsculas)")
    })
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountTypeResponse> create(@Valid @RequestBody AccountTypeRequest request) {
        AccountTypeResponse response = mapper.entityToDto(service.create(mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar un tipo de cuenta (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tipo de cuenta actualizado"),
            @ApiResponse(responseCode = "400", description = "Nombre inválido o id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe el tipo de cuenta"),
            @ApiResponse(responseCode = "409", description = "Ya existe un tipo con ese nombre (sin distinguir mayúsculas)")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountTypeResponse> update(@PathVariable Long id,
                                                      @Valid @RequestBody AccountTypeRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(id, mapper.dtoToEntity(request))));
    }

    @Operation(summary = "Eliminar un tipo de cuenta sin cuentas asociadas (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Tipo de cuenta eliminado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe el tipo de cuenta"),
            @ApiResponse(responseCode = "409", description = "El tipo tiene cuentas asociadas")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
