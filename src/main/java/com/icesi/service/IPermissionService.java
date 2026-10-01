package com.icesi.service;

import com.icesi.model.Permission;
import java.util.List;

public interface IPermissionService {
    Permission create(String name, String description);
    Permission getById(Long id);
    List<Permission> getAll();
    Permission update(Long id, String name, String description);
    void delete(Long id);
}