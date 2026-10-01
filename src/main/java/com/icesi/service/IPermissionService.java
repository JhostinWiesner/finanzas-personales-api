package com.icesi.service;

import com.icesi.model.Permission;
import java.util.List;

public interface IPermissionService {

    Permission create(Permission permission);
    
    Permission getById(Long id);
    
    List<Permission> getAll();
    
    Permission update(Long id, Permission permissionDetails);
    
    void delete(Long id);
}