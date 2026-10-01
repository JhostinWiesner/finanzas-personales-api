package com.icesi.service;

import com.icesi.model.UserProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IUserProfileService {

    UserProfile createOrUpdateProfile(Long accountId, String academicProgram, String currency);

    UserProfile findByAccountId(Long accountId);

    Page<UserProfile> findAll(Pageable pageable);

    List<UserProfile> findByAcademicProgram(String academicProgram);

    List<UserProfile> findByCurrency(String currency);

    UserProfile updateAcademicProgram(Long accountId, String newAcademicProgram);

    UserProfile updateCurrency(Long accountId, String newCurrency);

    void deleteProfile(Long accountId);
}
