package com.icesi.config;

import com.icesi.security.AdminSessionFilter;
import com.icesi.security.CustomUserDetailsService;
import com.icesi.security.IJwtService;
import com.icesi.security.JwtAuthenticationFilter;
import com.icesi.security.NotAdminAccountException;
import com.icesi.security.SecurityUser;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.DelegatingAuthenticationFailureHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.LinkedHashMap;

@Configuration
@EnableMethodSecurity
public class WebSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain securityRestFilterChain(HttpSecurity http, IJwtService jwtService,
            CustomUserDetailsService userDetailsService,
            @Qualifier("restCorsConfigurationSource") CorsConfigurationSource corsSource) throws Exception {
        return http
                .securityMatcher("/rest/**")
                .cors(cors -> cors.configurationSource(corsSource))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/rest/public/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                // Se instancia aqui y no como bean: un bean Filter se registraria tambien para el MVC.
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userDetailsService),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain securityMVCFilterChain(HttpSecurity http,
            CustomUserDetailsService userDetailsService, PasswordEncoder passwordEncoder) throws Exception {
        return http
                .securityMatcher("/mvc/**")
                .authenticationManager(adminOnlyAuthenticationManager(userDetailsService, passwordEncoder))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/mvc/auth/login").permitAll()
                        .anyRequest().hasRole("ADMIN"))
                .formLogin(form -> form
                        .loginPage("/mvc/auth/login")
                        .loginProcessingUrl("/mvc/auth/login")
                        .defaultSuccessUrl("/mvc", true)
                        .failureHandler(panelFailureHandler())
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/mvc/auth/logout")
                        .logoutSuccessUrl("/mvc/auth/login?logout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())
                .exceptionHandling(ex -> ex.accessDeniedPage("/mvc/auth/access-denied"))
                // Como el filtro JWT, no es un bean. Va despues del CSRF y antes de cualquier accion.
                .addFilterBefore(new AdminSessionFilter(userDetailsService), LogoutFilter.class)
                .build();
    }

    /**
     * Gestor propio del panel, sin padre y sin ser bean: si fuera un proveedor más, un rechazo podría reintentarse con
     * el gestor global. La comprobación del rol corre después de validar la contraseña y el estado de la cuenta, así
     * que solo quien tiene las credenciales correctas sabe que la cuenta no es de administrador.
     */
    private static AuthenticationManager adminOnlyAuthenticationManager(
            CustomUserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setPostAuthenticationChecks(user -> {
            if (!((SecurityUser) user).isAdmin()) {
                throw new NotAdminAccountException();
            }
        });
        return new ProviderManager(provider);
    }

    private static AuthenticationFailureHandler panelFailureHandler() {
        LinkedHashMap<Class<? extends AuthenticationException>, AuthenticationFailureHandler> handlers =
                new LinkedHashMap<>();
        handlers.put(NotAdminAccountException.class,
                new SimpleUrlAuthenticationFailureHandler("/mvc/auth/login?notAdmin=true"));
        return new DelegatingAuthenticationFailureHandler(handlers,
                new SimpleUrlAuthenticationFailureHandler("/mvc/auth/login?error=true"));
    }

    @Bean
    @Order(3)
    public SecurityFilterChain fallbackFilterChain(HttpSecurity http,
            @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled) throws Exception {
        // La consola H2 solo existe en dev; con ella deshabilitada su ruta cae en denyAll como cualquier otra.
        if (h2ConsoleEnabled) {
            http.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
                    .headers(h -> h.frameOptions(f -> f.sameOrigin()));
        }
        return http
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/", "/error", "/css/**", "/js/**", "/images/**").permitAll();
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers("/h2-console/**").permitAll();
                    }
                    // Solo la ruta exacta: el resto de Actuator no se expone.
                    auth.requestMatchers("/actuator/health").permitAll();
                    auth.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                            .anyRequest().denyAll();
                })
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}