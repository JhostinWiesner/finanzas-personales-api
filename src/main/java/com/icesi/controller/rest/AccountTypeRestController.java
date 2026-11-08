package com.icesi.controller.rest;

import com.icesi.dto.request.AccountTypeRequest;
import com.icesi.dto.response.AccountTypeResponse;
import com.icesi.mapper.AccountTypeMapper;
import com.icesi.service.IFinancialAccountTypeService;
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

@RestController
@RequestMapping("/rest/account-types")
@RequiredArgsConstructor
public class AccountTypeRestController {

    private final IFinancialAccountTypeService service;
    private final AccountTypeMapper mapper;

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<AccountTypeResponse>> findAll() {
        return ResponseEntity.ok(service.findAll().stream().map(mapper::entityToDto).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<AccountTypeResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountTypeResponse> create(@Valid @RequestBody AccountTypeRequest request) {
        AccountTypeResponse response = mapper.entityToDto(service.create(mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountTypeResponse> update(@PathVariable Long id,
                                                      @Valid @RequestBody AccountTypeRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(id, mapper.dtoToEntity(request))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
