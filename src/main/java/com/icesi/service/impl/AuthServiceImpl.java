package com.icesi.service.impl;

import com.icesi.security.CustomUserDetailsService;
import com.icesi.security.IJwtService;
import com.icesi.security.SecurityUser;
import com.icesi.service.IAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements IAuthService {

    private static final String INVALID_CREDENTIALS = "Credenciales inválidas.";

    private final CustomUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final IJwtService jwtService;

    @Override
    public String login(String email, String password) {
        UserDetails user;
        try {
            user = userDetailsService.loadUserByUsername(email);
        } catch (UsernameNotFoundException e) {
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        if (!passwordEncoder.matches(password, user.getPassword()) || !user.isEnabled()) {
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        return jwtService.generateToken((SecurityUser) user);
    }
}
