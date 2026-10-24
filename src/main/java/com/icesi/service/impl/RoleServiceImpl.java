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

    // Registration and the security config depend on these names, so they can't be renamed or deleted.
    private static final Set<String> SYSTEM_ROLES = Set.of("ADMIN", "USER");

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
                .orElseThrow(() -> new EntityNotFoundException("No se encontró el rol con id: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public Role getByName(String name) {
        String normalizedName = normalizeName(name);
        return roleRepository.findByName(normalizedName)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró el rol con nombre: " + normalizedName));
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
        if (isSystemRole(role) && !role.getName().equals(normalizedName)) {
            throw new ValidationException("El rol del sistema " + role.getName() + " no se puede renombrar.");
        }
        ensureUniqueName(normalizedName, id);

        role.setName(normalizedName);
        role.setPermissions(resolvePermissions(permissionIds));
        return roleRepository.save(role);
    }

    @Override
    public Role assignPermission(Long roleId, Long permissionId) {
        Role role = getById(roleId);
        Permission permission = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró el permiso con id: " + permissionId));
        Set<Permission> permissions = new HashSet<>(role.getPermissions());
        permissions.add(permission);
        role.setPermissions(permissions);
        return roleRepository.save(role);
    }

    @Override
    public Role removePermission(Long roleId, Long permissionId) {
        Role role = getById(roleId);
        Set<Permission> permissions = new HashSet<>(role.getPermissions());
        boolean removed = permissions.removeIf(permission -> Objects.equals(permission.getId(), permissionId));
        if (removed && permissions.isEmpty()) {
            throw new ValidationException("No se puede quitar el último permiso: un rol debe tener al menos un permiso.");
        }
        role.setPermissions(permissions);
        return roleRepository.save(role);
    }

    @Override
    public void delete(Long id) {
        Role role = getById(id);
        if (isSystemRole(role)) {
            throw new ValidationException("El rol del sistema " + role.getName() + " no se puede eliminar.");
        }
        if (!role.getAccessAccounts().isEmpty()) {
            throw new ConflictException("No se puede eliminar un rol asignado a cuentas de acceso.");
        }
        roleRepository.delete(role);
    }

    private boolean isSystemRole(Role role) {
        return SYSTEM_ROLES.contains(role.getName());
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("El nombre del rol es obligatorio.");
        }
        return name.trim();
    }

    private void ensureUniqueName(String name, Long currentRoleId) {
        Optional<Role> existingRole = roleRepository.findByName(name);
        if (existingRole.isPresent()
                && !Objects.equals(existingRole.get().getId(), currentRoleId)) {
            throw new ConflictException("Ya existe un rol con ese nombre.");
        }
    }

    private Set<Permission> resolvePermissions(Set<Long> permissionIds) {
        if (permissionIds == null || permissionIds.isEmpty()) {
            throw new ValidationException("Un rol debe tener al menos un permiso.");
        }

        List<Permission> permissions = permissionRepository.findAllById(permissionIds);
        if (permissions.size() != permissionIds.size()) {
            throw new EntityNotFoundException("Uno o más permisos no existen.");
        }

        return new HashSet<>(permissions);
    }
}
