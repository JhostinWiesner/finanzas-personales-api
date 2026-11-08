package com.icesi.controller.rest;

import com.icesi.dto.request.LoginRequest;
import com.icesi.dto.request.RegisterRequest;
import com.icesi.dto.response.ProfileResponse;
import com.icesi.dto.response.TokenResponse;
import com.icesi.exception.ValidationException;
import com.icesi.mapper.ProfileMapper;
import com.icesi.model.AccessAccount;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/rest/public/auth")
@RequiredArgsConstructor
public class AuthRestController {

    private final IAuthService authService;
    private final IAccessAccountService accessAccountService;
    private final ProfileMapper profileMapper;

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        String token = authService.login(request.email(), request.password());
        return ResponseEntity.ok(new TokenResponse(token));
    }

    /** Autorregistro: crea la cuenta y devuelve su perfil; no inicia sesión ni devuelve token. */
    @PostMapping("/register")
    public ResponseEntity<ProfileResponse> register(@Valid @RequestBody RegisterRequest request) {
        if (!request.passwordsMatch()) {
            throw new ValidationException("Las contraseñas no coinciden.");
        }
        AccessAccount saved = accessAccountService.registerStudentOrStaff(
                profileMapper.dtoToEntity(request), request.password(),
                request.academicProgramId(), request.currencyCode());
        return ResponseEntity.status(HttpStatus.CREATED).body(profileMapper.entityToDto(saved));
    }
}
