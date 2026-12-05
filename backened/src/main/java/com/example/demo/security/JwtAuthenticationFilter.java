package com.example.demo.security;

import com.example.demo.repository.CollegeRepository;
import com.example.demo.repository.MentorRepository;
import com.example.demo.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Bearer-token authentication. Tokens are only accepted from the Authorization header
 * (no cookies, so CSRF is not possible). Each request re-checks that the account still
 * exists, still has that email and still has that role, so deleted or demoted accounts
 * lose access immediately.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;
    private final MentorRepository mentorRepository;
    private final CollegeRepository collegeRepository;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, UserRepository userRepository,
                                   MentorRepository mentorRepository, CollegeRepository collegeRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
        this.mentorRepository = mentorRepository;
        this.collegeRepository = collegeRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            jwtUtil.parse(header.substring(7).trim())
                    .flatMap(this::confirm)
                    .ifPresent(p -> {
                        var auth = new UsernamePasswordAuthenticationToken(
                                p, null, List.of(new SimpleGrantedAuthority("ROLE_" + p.role())));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    });
        }
        chain.doFilter(request, response);
    }

    private Optional<AuthPrincipal> confirm(AuthPrincipal p) {
        switch (p.role()) {
            case AuthPrincipal.USER, AuthPrincipal.ADMIN -> {
                return userRepository.findById(p.id())
                        .filter(u -> u.getEmail().equalsIgnoreCase(p.email()))
                        .filter(u -> p.role().equals(u.getRole() == null ? AuthPrincipal.USER : u.getRole()))
                        .map(u -> p);
            }
            case AuthPrincipal.MENTOR -> {
                return mentorRepository.findById(p.id())
                        .filter(m -> m.getEmail().equalsIgnoreCase(p.email()))
                        .map(m -> p);
            }
            case AuthPrincipal.COLLEGE -> {
                return collegeRepository.findById(p.id())
                        .filter(c -> c.getEmail().equalsIgnoreCase(p.email()))
                        .map(c -> p);
            }
            default -> {
                return Optional.empty();
            }
        }
    }
}
