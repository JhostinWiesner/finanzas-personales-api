package com.icesi.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.icesi.model.AccessAccount;

import java.util.List;
import java.util.Optional;

public interface IAccessAccountRepository
        extends JpaRepository<AccessAccount, Long>, JpaSpecificationExecutor<AccessAccount> {

    Optional<AccessAccount> findByEmail(String email);

    /** La cuenta con todo lo que necesita {@code SecurityUser}, en una sola consulta. */
    @EntityGraph(attributePaths = {"userSettings", "roles", "roles.permissions"})
    Optional<AccessAccount> findWithAuthoritiesById(Long id);

    boolean existsByEmail(String email);

    List<AccessAccount> findByStatus(Character status);

    List<AccessAccount> findByRoles_Name(String roleName);
}
