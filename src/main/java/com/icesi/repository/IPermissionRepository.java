package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.Permission;

public interface IPermissionRepository extends JpaRepository<Permission, Long> {
    
}
