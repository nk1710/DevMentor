package com.example.demo.config;

import com.example.demo.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Value("${cors.allowed-origins}")
    private String allowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** The JWT filter is added to the security chain only, not as a second servlet filter. */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> reg = new FilterRegistrationBean<>(filter);
        reg.setEnabled(false);
        return reg;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            // Stateless bearer-token API, no cookies: CSRF does not apply.
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                .referrerPolicy(r -> r.policy(
                    org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> json(res, 401, "Authentication required"))
                .accessDeniedHandler((req, res, ex) -> json(res, 403, "Access denied")))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/", "/health", "/api", "/actuator/health", "/api/agora/health", "/error").permitAll()
                .requestMatchers(HttpMethod.POST,
                        "/api/users/register", "/api/users/login",
                        "/api/mentors/register", "/api/mentors/login",
                        "/api/colleges/register", "/api/colleges/login",
                        "/api/auth/**", "/api/contact",
                        "/api/payments/webhook").permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/api/mentors/all", "/api/mentors/search", "/api/mentors/{id}",
                        "/api/slots/available/*", "/api/files/*/*").permitAll()
                // Admin-only
                .requestMatchers(HttpMethod.GET,
                        "/api/users/all", "/api/bookings/all", "/api/mentors/admin/all",
                        "/api/colleges/all", "/api/colleges/sessions/all").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE,
                        "/api/users/*", "/api/mentors/*", "/api/colleges/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT,
                        "/api/bookings/status/*", "/api/colleges/upgrade/*",
                        "/api/colleges/sessions/*/status", "/api/mentors/*/approval").hasRole("ADMIN")
                .requestMatchers("/api/payments/admin/**").hasRole("ADMIN")
                // Role-specific
                .requestMatchers("/api/payments/**").hasRole("USER")
                .requestMatchers(HttpMethod.GET, "/api/bookings/user").hasRole("USER")
                .requestMatchers(HttpMethod.POST, "/api/slots/add/*").hasRole("MENTOR")
                .requestMatchers(HttpMethod.GET, "/api/slots/mine").hasRole("MENTOR")
                .requestMatchers(HttpMethod.DELETE, "/api/slots/*").hasRole("MENTOR")
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void json(jakarta.servlet.http.HttpServletResponse res, int status, String msg)
            throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.getWriter().write("{\"error\":\"" + msg + "\"}");
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .toList();
        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowCredentials(false);
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
