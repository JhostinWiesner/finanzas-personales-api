package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.UserProfile;

public interface IUserProfileRepository extends JpaRepository<UserProfile, Long> {
    
}
