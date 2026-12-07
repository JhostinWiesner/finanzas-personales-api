package com.icesi.security;

import com.icesi.model.AccessAccount;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@Getter
public class SecurityUser implements UserDetails {

    private final Long id;
    private final String username;
    private final String password;
    private final String fullName;
    private final boolean enabled;
    /** Moneda base; {@code null} mientras la cuenta no la haya elegido. */
    private final String currencyCode;
    private final Set<GrantedAuthority> authorities = new HashSet<>();

    public SecurityUser(AccessAccount account) {
        this.id = account.getId();
        this.username = account.getEmail();
        this.password = account.getPasswordHash();
        this.fullName = account.getFullName();
        this.enabled = Character.valueOf('A').equals(account.getStatus());
        this.currencyCode = account.getUserSettings() == null ? null : account.getUserSettings().getCurrencyCode();

        account.getRoles().forEach(role -> {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getName()));
            role.getPermissions().forEach(p ->
                    authorities.add(new SimpleGrantedAuthority(p.getName())));
        });
    }

    /** Único criterio de acceso al panel MVC: el rol, no un permiso suelto. */
    public boolean isAdmin() {
        return authorities.contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }
}