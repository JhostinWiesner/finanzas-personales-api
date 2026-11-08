package com.icesi.controller.rest;

import com.icesi.dto.request.CategoryRequest;
import com.icesi.dto.request.CategoryUpdateRequest;
import com.icesi.dto.response.CategoryResponse;
import com.icesi.mapper.CategoryMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.ICategoryService;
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

@RestController
@RequestMapping("/rest/categories")
@RequiredArgsConstructor
public class CategoryRestController {

    private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

    private final ICategoryService service;
    private final CategoryMapper mapper;

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<CategoryResponse>> findAll(@AuthenticationPrincipal SecurityUser user,
                                                          @RequestParam(required = false) Character type) {
        return ResponseEntity.ok(service.findAll(user.getId(), type).stream().map(mapper::entityToDto).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<CategoryResponse> findById(@AuthenticationPrincipal SecurityUser user,
                                                     @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<CategoryResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                   @Valid @RequestBody CategoryRequest request) {
        CategoryResponse response = mapper.entityToDto(service.create(user.getId(), isAdmin(user),
                Boolean.TRUE.equals(request.global()), mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<CategoryResponse> update(@AuthenticationPrincipal SecurityUser user,
                                                   @PathVariable Long id,
                                                   @Valid @RequestBody CategoryUpdateRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(
                service.update(user.getId(), isAdmin(user), id, mapper.dtoToEntity(request))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        service.delete(user.getId(), isAdmin(user), id);
        return ResponseEntity.noContent().build();
    }

    private boolean isAdmin(SecurityUser user) {
        return user.getAuthorities().stream().anyMatch(a -> ADMIN_AUTHORITY.equals(a.getAuthority()));
    }
}
