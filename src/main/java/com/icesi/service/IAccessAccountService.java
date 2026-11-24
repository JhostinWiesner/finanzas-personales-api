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

    /**
     * Busca cuentas combinando (con "y") los criterios presentes: {@code text} (el nombre o el correo contiene el
     * texto, sin distinguir mayusculas; se recorta a 100 caracteres y {@code %}, {@code _} y {@code \} son literales),
     * {@code roleName} (nombre de un rol existente) y {@code status} ("A" o "I"). Un criterio vacio o invalido se
     * descarta sin error. El orden es siempre por nombre completo y luego por id; solo se usan el numero y el tamano
     * de pagina de {@code pageable} (nulo o sin paginar: pagina 0 de 10; pagina negativa: 0).
     */
    Page<AccessAccount> search(String text, String roleName, String status, Pageable pageable);

    AccessAccount updateAccount(Long id, AccessAccount accountDetails);

    /** Reemplaza nombre y foto de la propia cuenta; una foto nula o en blanco la quita. El correo no cambia. */
    AccessAccount updateProfile(Long id, String fullName, String photo);

    void changePassword(Long id, String oldPassword, String newPassword);

    /**
     * Restablece la contrasena de la cuenta sin pedir la anterior (RF7). Aplica la politica de contrasenas, acepta una
     * igual a la actual y no revisa el estado de la cuenta. Quien la invoca decide si el solicitante puede hacerlo.
     */
    void resetPassword(Long id, String newPassword);

    void activateAccount(Long id);

    void deactivateAccount(Long id);

    AccessAccount assignRole(Long accountId, String roleName);

    AccessAccount removeRole(Long accountId, String roleName);

    void deleteAccount(Long id);
}
