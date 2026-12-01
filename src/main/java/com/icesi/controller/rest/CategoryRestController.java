package com.icesi.controller.rest;

import com.icesi.dto.request.CategoryRequest;
import com.icesi.dto.request.CategoryUpdateRequest;
import com.icesi.dto.response.CategoryResponse;
import com.icesi.mapper.CategoryMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.ICategoryService;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@Tag(name = "Categorías", description = "Categorías globales (administradas por ADMIN) y propias de cada usuario")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/rest/categories")
@RequiredArgsConstructor
public class CategoryRestController {

    private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";
    private static final String FINANCE_WRITE_AUTHORITY = "FINANCE_WRITE";

    private final ICategoryService service;
    private final CategoryMapper mapper;

    @Operation(summary = "Listar las categorías visibles (globales y propias; filtro opcional por tipo)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Categorías visibles para el usuario"),
            @ApiResponse(responseCode = "400", description = "El filtro type no es I ni G"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin FINANCE_READ ni CATALOG_ADMIN")
    })
    @GetMapping
    @PreAuthorize("hasAnyAuthority('FINANCE_READ', 'CATALOG_ADMIN')")
    public ResponseEntity<List<CategoryResponse>> findAll(@AuthenticationPrincipal SecurityUser user,
                                                          @RequestParam(required = false) Character type) {
        return ResponseEntity.ok(service.findAll(user.getId(), type).stream().map(mapper::entityToDto).toList());
    }

    @Operation(summary = "Consultar una categoría")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Categoría encontrada"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin FINANCE_READ ni CATALOG_ADMIN"),
            @ApiResponse(responseCode = "404", description = "No existe, o es propia de otro usuario")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('FINANCE_READ', 'CATALOG_ADMIN')")
    public ResponseEntity<CategoryResponse> findById(@AuthenticationPrincipal SecurityUser user,
                                                     @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), id)));
    }

    @Operation(summary = "Crear una categoría propia o, si es ADMIN, global")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Categoría creada", content = @Content(schema = @Schema(implementation = CategoryResponse.class))),
            @ApiResponse(responseCode = "400", description = "Nombre o tipo inválidos"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin FINANCE_WRITE ni CATALOG_ADMIN; un USER intenta crear una global; o quien solo gestiona el catálogo (CATALOG_ADMIN sin FINANCE_WRITE) intenta crear una propia"),
            @ApiResponse(responseCode = "409", description = "Ya existe una categoría con ese nombre")
    })
    @PostMapping
    @PreAuthorize("hasAnyAuthority('FINANCE_WRITE', 'CATALOG_ADMIN')")
    public ResponseEntity<CategoryResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                   @Valid @RequestBody CategoryRequest request) {
        CategoryResponse response = mapper.entityToDto(service.create(user.getId(),
                hasAuthority(user, ADMIN_AUTHORITY), hasAuthority(user, FINANCE_WRITE_AUTHORITY),
                Boolean.TRUE.equals(request.global()), mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar una categoría")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Categoría actualizada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin FINANCE_WRITE ni CATALOG_ADMIN; un USER intenta cambiar una global; o quien solo gestiona el catálogo intenta cambiar una propia"),
            @ApiResponse(responseCode = "404", description = "No existe, o es propia de otro usuario"),
            @ApiResponse(responseCode = "409", description = "Nombre repetido o la categoría tiene movimientos, recurrentes o presupuestos")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('FINANCE_WRITE', 'CATALOG_ADMIN')")
    public ResponseEntity<CategoryResponse> update(@AuthenticationPrincipal SecurityUser user,
                                                   @PathVariable Long id,
                                                   @Valid @RequestBody CategoryUpdateRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(
                service.update(user.getId(), hasAuthority(user, ADMIN_AUTHORITY),
                hasAuthority(user, FINANCE_WRITE_AUTHORITY), id, mapper.dtoToEntity(request))));
    }

    @Operation(summary = "Eliminar una categoría sin usos")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Categoría eliminada"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin FINANCE_WRITE ni CATALOG_ADMIN; un USER intenta eliminar una global; o quien solo gestiona el catálogo intenta eliminar una propia"),
            @ApiResponse(responseCode = "404", description = "No existe, o es propia de otro usuario"),
            @ApiResponse(responseCode = "409", description = "La categoría tiene movimientos, recurrentes o presupuestos")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('FINANCE_WRITE', 'CATALOG_ADMIN')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        service.delete(user.getId(), hasAuthority(user, ADMIN_AUTHORITY),
                hasAuthority(user, FINANCE_WRITE_AUTHORITY), id);
        return ResponseEntity.noContent().build();
    }

    private boolean hasAuthority(SecurityUser user, String authority) {
        return user.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }
}
