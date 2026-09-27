package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.UserProfile;

import java.util.List;

public interface IUserProfileRepository extends JpaRepository<UserProfile, Long> {

    List<UserProfile> findByAcademicProgram(String academicProgram);

    List<UserProfile> findByCurrency(String currency);
}
