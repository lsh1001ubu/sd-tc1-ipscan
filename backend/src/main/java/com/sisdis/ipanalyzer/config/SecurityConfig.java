package com.sisdis.ipanalyzer.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sisdis.ipanalyzer.service.CustomUserDetailsService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SecurityConfig(CustomUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(List.of(provider));
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // Disabled for simplicity in REST communications
            .authorizeHttpRequests(auth -> auth
                // Public visual and auth endpoints
                .requestMatchers("/", "/index.html", "/css/**", "/js/**", "/api/auth/register", "/api/public/plans").permitAll()
                // Websocket connection endpoint
                .requestMatchers("/ws/analysis/**").permitAll()
                // Admin dashboard page and admin API
                .requestMatchers("/admin.html", "/api/admin/**").hasRole("ADMIN")
                // User dashboard and standard user/scanning APIs
                .requestMatchers("/dashboard.html", "/api/analysis/**", "/api/user/**").hasAnyRole("USER", "ADMIN")
                // Any other request must be authenticated
                .anyRequest().authenticated()
            )
            .formLogin(login -> login
                .loginProcessingUrl("/api/auth/login")
                .successHandler((request, response, authentication) -> {
                    response.setStatus(HttpServletResponse.SC_OK);
                    response.setContentType("application/json");
                    Map<String, Object> data = new HashMap<>();
                    data.put("success", true);
                    data.put("username", authentication.getName());
                    data.put("role", authentication.getAuthorities().iterator().next().getAuthority());
                    objectMapper.writeValue(response.getOutputStream(), data);
                })
                .failureHandler((request, response, exception) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    Map<String, Object> data = new HashMap<>();
                    data.put("success", false);
                    data.put("message", "Usuario o contraseña incorrectos.");
                    objectMapper.writeValue(response.getOutputStream(), data);
                })
            )
            .logout(logout -> logout
                .logoutRequestMatcher(new AntPathRequestMatcher("/api/auth/logout", "POST"))
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.OK))
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    String path = request.getRequestURI();
                    // If requesting HTML pages, redirect to landing
                    if (path.endsWith(".html") || path.equals("/") || !path.startsWith("/api/")) {
                        response.sendRedirect("/index.html");
                    } else {
                        // REST endpoint: return 401 JSON
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json");
                        Map<String, Object> data = new HashMap<>();
                        data.put("success", false);
                        data.put("message", "Requiere inicio de sesión.");
                        objectMapper.writeValue(response.getOutputStream(), data);
                    }
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    String path = request.getRequestURI();
                    if (path.endsWith(".html") || !path.startsWith("/api/")) {
                        response.sendRedirect("/index.html?error=forbidden");
                    } else {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType("application/json");
                        Map<String, Object> data = new HashMap<>();
                        data.put("success", false);
                        data.put("message", "Acceso denegado. Permisos insuficientes.");
                        objectMapper.writeValue(response.getOutputStream(), data);
                    }
                })
            );

        return http.build();
    }
}
