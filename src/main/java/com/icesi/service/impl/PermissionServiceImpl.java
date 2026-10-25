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
            throw new ConflictException("Ya existe un permiso con el nombre " + normalizedName + ".");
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
                .orElseThrow(() -> new EntityNotFoundException("No se encontró el permiso con id: " + id));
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
            throw new ConflictException("Ya existe un permiso con el nombre " + normalizedName + ".");
        }

        permission.setName(normalizedName);
        permission.setDescription(description);
        return permissionRepository.save(permission);
    }

    @Override
    public void delete(Long id) {
        Permission permission = getById(id);
        if (!permission.getRoles().isEmpty()) {
            throw new ConflictException("No se puede eliminar un permiso asignado a un rol.");
        }

        permissionRepository.delete(permission);
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("El nombre del permiso es obligatorio.");
        }
        return name.trim();
    }
}
