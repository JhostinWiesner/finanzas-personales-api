package com.icesi.service;

import com.icesi.model.Role;

import java.util.List;
import java.util.Set;

public interface IRoleService {

    default List<Role> findAll() { return getAll(); }

    default Role findById(Long id) { return getById(id); }

    Role create(String name, Set<Long> permissionIds);

    Role getById(Long id);

    Role getByName(String name);

    List<Role> getAll();

    Role update(Long id, String name, Set<Long> permissionIds);

    Role assignPermission(Long roleId, Long permissionId);

    Role removePermission(Long roleId, Long permissionId);

    void delete(Long id);
}
