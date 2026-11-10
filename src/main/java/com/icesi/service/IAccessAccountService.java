package com.icesi.service;

import com.icesi.model.AccessAccount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IAccessAccountService {

    AccessAccount registerStudentOrStaff(AccessAccount account, String rawPassword, Long academicProgramId, String currencyCode);

    AccessAccount createAdminAccount(AccessAccount account, String rawPassword);

    AccessAccount findById(Long id);

    AccessAccount findByEmail(String email);

    Page<AccessAccount> findAll(Pageable pageable);

    List<AccessAccount> findByStatus(Character status);

    List<AccessAccount> findByRoleName(String roleName);

    AccessAccount updateAccount(Long id, AccessAccount accountDetails);

    /** Reemplaza nombre y foto de la propia cuenta; una foto nula o en blanco la quita. El correo no cambia. */
    AccessAccount updateProfile(Long id, String fullName, String photo);

    void changePassword(Long id, String oldPassword, String newPassword);

    void activateAccount(Long id);

    void deactivateAccount(Long id);

    AccessAccount assignRole(Long accountId, String roleName);

    AccessAccount removeRole(Long accountId, String roleName);

    void deleteAccount(Long id);
}
