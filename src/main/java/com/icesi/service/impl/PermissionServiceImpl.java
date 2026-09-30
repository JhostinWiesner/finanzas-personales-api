package com.icesi.service.impl;

import com.icesi.model.Permission;
import com.icesi.repository.IPermissionRepository;
import com.icesi.service.IPermissionService;
import com.icesi.model.Role;

import com.icesi.exception.BadRequestException;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;

@Service
public class PermissionServiceImpl implements IPermissionService {

    private final IPermissionRepository permissionRepository;

    public PermissionServiceImpl(IPermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    @Override
    public Permission createPermission(String name, String description) {
        if (permissionRepository.existsByName(name)) {
            throw new BadRequestException("Permission with name " + name + " already exists.");
        }
        Permission permission = Permission.builder()
                .name(name)
                .description(description)
                .build();
        return permissionRepository.save(permission);
    }

    @Override
    public Permission getPermissionById(Long id) {
        return permissionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Permission not found with id: " + id));
    }

    @Override
    public List<Permission> getAllPermissions() {
        return permissionRepository.findAll();
    }

    @Override
    public Permission updatePermission(Long id, Permission permissionDetails) {
        Permission permission = getPermissionById(id);
        permission.setName(permissionDetails.getName());
        permission.setDescription(permissionDetails.getDescription());
        return permissionRepository.save(permission);
    }

    @Override
    public void deletePermission(Long id) {
        Permission permission = getPermissionById(id);
        for (Role role : new HashSet<>(permission.getRoles())) {
            role.getPermissions().remove(permission);
        }
        permission.getRoles().clear();

        permissionRepository.delete(permission);
    }
}