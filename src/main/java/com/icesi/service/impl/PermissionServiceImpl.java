package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Permission;
import com.icesi.repository.IPermissionRepository;
import com.icesi.service.IPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements IPermissionService {

    private final IPermissionRepository permissionRepository;

    @Override
    public Permission create(String name, String description) {
        String normalizedName = normalizeName(name);

        if (permissionRepository.existsByName(normalizedName)) {
            throw new ConflictException("Permission with name " + normalizedName + " already exists");
        }

        Permission permission = Permission.builder()
                .name(normalizedName)
                .description(description)
                .build();
        return permissionRepository.save(permission);
    }

    @Override
    public Permission getById(Long id) {
        return permissionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Permission not found with id: " + id));
    }

    @Override
    public List<Permission> getAll() {
        return permissionRepository.findAll();
    }

    @Override
    public Permission update(Long id, String name, String description) {
        Permission permission = getById(id);
        String normalizedName = normalizeName(name);

        Optional<Permission> existingPermission = permissionRepository.findByName(normalizedName);
        if (existingPermission.isPresent()
                && !Objects.equals(existingPermission.get().getId(), permission.getId())) {
            throw new ConflictException("Permission with name " + normalizedName + " already exists");
        }

        permission.setName(normalizedName);
        permission.setDescription(description);
        return permissionRepository.save(permission);
    }

    @Override
    public void delete(Long id) {
        Permission permission = getById(id);
        if (!permission.getRoles().isEmpty()) {
            throw new ConflictException("Permission cannot be deleted while assigned to a role");
        }

        permissionRepository.delete(permission);
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Permission name is required");
        }
        return name.trim();
    }
}
