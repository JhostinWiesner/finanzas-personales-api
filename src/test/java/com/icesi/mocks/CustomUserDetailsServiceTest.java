package com.icesi.mocks;

import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.security.CustomUserDetailsService;
import com.icesi.security.SecurityUser;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CustomUserDetailsService: carga de usuarios para el login")
class CustomUserDetailsServiceTest {

    @Mock
    private IAccessAccountRepository accessAccountRepository;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    private AccessAccount account() {
        Permission permission = Permission.builder().id(1L).name("USER_READ").build();
        Role role = Role.builder().id(1L).name("ADMIN").permissions(Set.of(permission)).build();
        return AccessAccount.builder()
                .id(1L)
                .email("admin@example.com")
                .passwordHash("$2a$10$hash")
                .fullName("Carlos Gomez")
                .status('A')
                .roles(Set.of(role))
                .build();
    }

    @Test
    @DisplayName("Devuelve un SecurityUser buscando el email sin espacios y en minusculas")
    void loadsSecurityUserWithNormalizedEmail() {
        when(accessAccountRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(account()));

        UserDetails details = customUserDetailsService.loadUserByUsername("  Admin@EXAMPLE.com ");

        SecurityUser securityUser = assertInstanceOf(SecurityUser.class, details);
        assertEquals("admin@example.com", securityUser.getUsername());
        assertEquals("$2a$10$hash", securityUser.getPassword());
        assertEquals(1L, securityUser.getId());
        assertTrue(securityUser.isEnabled());
        verify(accessAccountRepository).findByEmail("admin@example.com");
    }

    @Test
    @DisplayName("Lanza UsernameNotFoundException si el email no existe")
    void throwsWhenEmailDoesNotExist() {
        when(accessAccountRepository.findByEmail("nadie@example.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> customUserDetailsService.loadUserByUsername("nadie@example.com"));
    }

    @Test
    @DisplayName("RN-06: loadById devuelve el usuario con sus roles y permisos vigentes")
    void loadsByIdWithAuthorities() {
        when(accessAccountRepository.findWithAuthoritiesById(1L)).thenReturn(Optional.of(account()));

        SecurityUser user = customUserDetailsService.loadById(1L).orElseThrow();

        assertEquals(1L, user.getId());
        assertEquals(Set.of("ROLE_ADMIN", "USER_READ"), user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).collect(Collectors.toSet()));
    }

    @Test
    @DisplayName("RN-06: loadById devuelve vacío si la cuenta ya no existe")
    void loadByIdIsEmptyWhenAccountDoesNotExist() {
        when(accessAccountRepository.findWithAuthoritiesById(99L)).thenReturn(Optional.empty());

        assertFalse(customUserDetailsService.loadById(99L).isPresent());
    }
}
