package com.icesi.service;

import com.icesi.model.Role;

import java.util.List;
import java.util.Set;

public interface IRoleService {

    Role create(String name, Set<Long> permissionIds);

    Role getById(Long id);

    Role getByName(String name);

    List<Role> findAll();

    Role update(Long id, String name, Set<Long> permissionIds);

    void delete(Long id);
}
