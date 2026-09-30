package com.icesi.service;

import com.icesi.model.Permission;
import java.util.List;

public interface IPermissionService {
    Permission createPermission(String name, String description);
    Permission getPermissionById(Long id);
    List<Permission> getAllPermissions();
    Permission updatePermission(Long id, Permission permissionDetails);
    void deletePermission(Long id);
}