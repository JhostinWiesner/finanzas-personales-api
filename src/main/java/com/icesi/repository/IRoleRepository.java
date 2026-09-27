package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.Role;

public interface IRoleRepository extends JpaRepository<Role, Long> {
    
}
