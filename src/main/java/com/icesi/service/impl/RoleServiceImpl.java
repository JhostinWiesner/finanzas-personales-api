package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.repository.IPermissionRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.service.IRoleService;

import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class RoleServiceImpl implements IRoleService {

    private final IRoleRepository roleRepository;
    private final IPermissionRepository permissionRepository;

    @Override
    public Role create(String name, Set<Long> permissionIds) {
        String normalizedName = normalizeName(name);
        ensureUniqueName(normalizedName, null);

        Role role = Role.builder()
                .name(normalizedName)
                .permissions(resolvePermissions(permissionIds))
                .build();

        return roleRepository.save(role);
    }

    @Override
    @Transactional(readOnly = true)
    public Role getById(Long id) {
        return roleRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Role not found with id: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public Role getByName(String name) {
        String normalizedName = normalizeName(name);
        return roleRepository.findByName(normalizedName)
                .orElseThrow(() -> new EntityNotFoundException("Role not found with name: " + normalizedName));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Role> getAll() {
        return roleRepository.findAll();
    }

    @Override
    public Role update(Long id, String name, Set<Long> permissionIds) {
        Role role = getById(id);
        String normalizedName = normalizeName(name);
        ensureUniqueName(normalizedName, id);

        role.setName(normalizedName);
        role.setPermissions(resolvePermissions(permissionIds));
        return roleRepository.save(role);
    }

    @Override
    public Role assignPermission(Long roleId, Long permissionId) {
        Role role = getById(roleId);
        Permission permission = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new EntityNotFoundException("Permission not found with id: " + permissionId));
        role.getPermissions().add(permission);
        return roleRepository.save(role);
    }

    @Override
    public Role removePermission(Long roleId, Long permissionId) {
        Role role = getById(roleId);
        role.getPermissions().removeIf(permission -> Objects.equals(permission.getId(), permissionId));
        return roleRepository.save(role);
    }

    @Override
    public void delete(Long id) {
        Role role = getById(id);
        if (!role.getAccessAccounts().isEmpty()) {
            throw new ConflictException("Cannot delete a role assigned to access accounts");
        }
        roleRepository.delete(role);
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Role name is required");
        }
        return name.trim();
    }

    private void ensureUniqueName(String name, Long currentRoleId) {
        Optional<Role> existingRole = roleRepository.findByName(name);
        if (existingRole.isPresent()
                && !Objects.equals(existingRole.get().getId(), currentRoleId)) {
            throw new ConflictException("A role with that name already exists");
        }
    }

    private Set<Permission> resolvePermissions(Set<Long> permissionIds) {
        if (permissionIds == null || permissionIds.isEmpty()) {
            throw new ValidationException("A role must have at least one permission");
        }

        List<Permission> permissions = permissionRepository.findAllById(permissionIds);
        if (permissions.size() != permissionIds.size()) {
            throw new EntityNotFoundException("One or more permissions do not exist");
        }

        return new HashSet<>(permissions);
    }
}
