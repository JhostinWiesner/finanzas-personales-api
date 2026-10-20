package com.icesi.service;

import com.icesi.model.Permission;
import java.util.List;

public interface IPermissionService {
    default List<Permission> findAll() { return getAll(); }
    default Permission findById(Long id) { return getById(id); }
    Permission create(String name, String description);
    Permission getById(Long id);
    List<Permission> getAll();
    Permission update(Long id, String name, String description);
    void delete(Long id);
}
