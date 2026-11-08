package com.icesi.controller.rest;

import com.icesi.dto.request.ChangePasswordRequest;
import com.icesi.dto.request.ProfileUpdateRequest;
import com.icesi.dto.request.SettingsRequest;
import com.icesi.dto.response.ProfileResponse;
import com.icesi.exception.ValidationException;
import com.icesi.mapper.ProfileMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IUserSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Autoservicio de la persona autenticada: todo opera sobre la cuenta del token. */
@RestController
@RequestMapping("/rest/me")
@RequiredArgsConstructor
public class ProfileRestController {

    private final IAccessAccountService accessAccountService;
    private final IUserSettingsService userSettingsService;
    private final ProfileMapper profileMapper;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(profile(user));
    }

    @PutMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProfileResponse> updateProfile(@AuthenticationPrincipal SecurityUser user,
                                                         @Valid @RequestBody ProfileUpdateRequest request) {
        accessAccountService.updateProfile(user.getId(), request.fullName(), request.photo());
        return ResponseEntity.ok(profile(user));
    }

    @PutMapping("/settings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProfileResponse> updateSettings(@AuthenticationPrincipal SecurityUser user,
                                                          @Valid @RequestBody SettingsRequest request) {
        userSettingsService.createOrUpdateSettings(user.getId(), request.academicProgramId(), request.currencyCode());
        return ResponseEntity.ok(profile(user));
    }

    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal SecurityUser user,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        if (!request.passwordsMatch()) {
            throw new ValidationException("Las contraseñas no coinciden.");
        }
        accessAccountService.changePassword(user.getId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    private ProfileResponse profile(SecurityUser user) {
        return profileMapper.entityToDto(accessAccountService.findById(user.getId()));
    }
}
