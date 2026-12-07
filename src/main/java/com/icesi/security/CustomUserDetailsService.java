package com.icesi.security;

import com.icesi.repository.IAccessAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final IAccessAccountRepository accessAccountRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return accessAccountRepository.findByEmail(email.trim().toLowerCase())
                .map(SecurityUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + email));
    }

    /** Estado, roles y permisos vigentes de una cuenta; vacío si ya no existe. */
    @Transactional(readOnly = true)
    public Optional<SecurityUser> loadById(Long id) {
        return accessAccountRepository.findWithAuthoritiesById(id).map(SecurityUser::new);
    }
}