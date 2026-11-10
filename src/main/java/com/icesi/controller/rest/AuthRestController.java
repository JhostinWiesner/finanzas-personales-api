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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación", description = "Inicio de sesión y registro; públicos, no requieren token")
@RestController
@RequestMapping("/rest/public/auth")
@RequiredArgsConstructor
public class AuthRestController {

    private final IAuthService authService;
    private final IAccessAccountService accessAccountService;
    private final ProfileMapper profileMapper;

    @Operation(summary = "Iniciar sesión y obtener el token JWT")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sesión iniciada; devuelve el token JWT"),
            @ApiResponse(responseCode = "400", description = "Correo o contraseña ausentes o con formato inválido"),
            @ApiResponse(responseCode = "401", description = "Credenciales inválidas", content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        String token = authService.login(request.email(), request.password());
        return ResponseEntity.ok(new TokenResponse(token));
    }

    /** Autorregistro: crea la cuenta y devuelve su perfil; no inicia sesión ni devuelve token. */
    @Operation(summary = "Registrar una cuenta nueva (rol USER)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cuenta creada; devuelve el perfil (no inicia sesión)", content = @Content(schema = @Schema(implementation = ProfileResponse.class))),
            @ApiResponse(responseCode = "400", description = "Correo fuera del dominio institucional, contraseñas que no coinciden, contraseña débil o campos inválidos"),
            @ApiResponse(responseCode = "404", description = "Programa académico o moneda inexistente"),
            @ApiResponse(responseCode = "409", description = "El correo ya está registrado")
    })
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
