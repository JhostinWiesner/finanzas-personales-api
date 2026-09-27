package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.AccessAccount;

import java.util.List;
import java.util.Optional;

public interface IAccessAccountRepository extends JpaRepository<AccessAccount, Long> {

    Optional<AccessAccount> findByEmail(String email);

    boolean existsByEmail(String email);

    List<AccessAccount> findByStatus(Character status);

    List<AccessAccount> findByRoles_Name(String roleName);
}
