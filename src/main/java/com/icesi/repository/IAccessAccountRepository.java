package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.AccessAccount;

public interface IAccessAccountRepository extends JpaRepository<AccessAccount, Long> {
    
}
