package com.icesi.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.Permission;


public interface IPermissionRepository extends JpaRepository<Permission, Long> {

    Optional<Permission> findByName(String name);
    boolean existsByName(String name);
    
}
