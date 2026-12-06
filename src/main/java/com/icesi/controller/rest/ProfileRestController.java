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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Perfil propio", description = "Datos y preferencias de la cuenta autenticada; cualquier usuario autenticado")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/rest/me")
@RequiredArgsConstructor
public class ProfileRestController {

    private final IAccessAccountService accessAccountService;
    private final IUserSettingsService userSettingsService;
    private final ProfileMapper profileMapper;

    @Operation(summary = "Ver mi perfil")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil de la cuenta del token"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido")
    })
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(profile(user));
    }

    @Operation(summary = "Actualizar mi nombre y mi foto")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Perfil actualizado"),
            @ApiResponse(responseCode = "400", description = "Nombre vacío o foto que no es una URL http o https"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido")
    })
    @PutMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProfileResponse> updateProfile(@AuthenticationPrincipal SecurityUser user,
                                                         @Valid @RequestBody ProfileUpdateRequest request) {
        accessAccountService.updateProfile(user.getId(), request.fullName(), request.photo());
        return ResponseEntity.ok(profile(user));
    }

    @Operation(summary = "Elegir mi moneda base (una sola vez)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Moneda fijada; devuelve el perfil"),
            @ApiResponse(responseCode = "400", description = "Moneda ausente, o la cuenta no tiene acceso a las funciones financieras (por ejemplo, un ADMIN sin rol USER)"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "404", description = "Moneda inexistente"),
            @ApiResponse(responseCode = "409", description = "La moneda base ya está definida y no se puede cambiar")
    })
    @PutMapping("/settings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProfileResponse> updateSettings(@AuthenticationPrincipal SecurityUser user,
                                                          @Valid @RequestBody SettingsRequest request) {
        userSettingsService.chooseCurrency(user.getId(), request.currencyCode());
        return ResponseEntity.ok(profile(user));
    }

    @Operation(summary = "Cambiar mi contraseña")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Contraseña cambiada"),
            @ApiResponse(responseCode = "400", description = "Contraseña actual incorrecta, confirmación distinta, contraseña débil o igual a la actual"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido")
    })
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
