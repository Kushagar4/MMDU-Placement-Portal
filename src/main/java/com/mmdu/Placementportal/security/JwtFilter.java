package com.mmdu.Placementportal.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private final JwtUtil            jwtUtil;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest  request,
                                    HttpServletResponse response,
                                    FilterChain         chain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        // ── Sirf /api/** ke liye JWT check ────────────────────
        // Web portal (/admin/**, /student/**, etc.) session-based
        // rehega — touch mat karo
        if (!path.startsWith("/api/")) {
            chain.doFilter(request, response);
            return;
        }

        // ── /api/auth/** ko skip ──────────────────────────────
        if (path.startsWith("/api/auth/")) {
            chain.doFilter(request, response);
            return;
        }

        // ── Authorization header check ────────────────────────
        String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"success\":false,\"message\":\"Token missing\"}");
            return;
        }

        String token = header.substring(7);

        if (!jwtUtil.validateToken(token)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"success\":false,\"message\":\"Token expired or invalid\"}");
            return;
        }

        // ── Token valid — auth set karo ───────────────────────
        String username = jwtUtil.extractUsername(token);
        String role     = jwtUtil.extractRole(token);

        // Role already "ROLE_" prefix ke saath hai JwtUtil mein
        // Double prefix avoid karo
        String authority = role.startsWith("ROLE_") ? role : "ROLE_" + role;

        var auth = new UsernamePasswordAuthenticationToken(
                userDetailsService.loadUserByUsername(username),
                null,
                List.of(new SimpleGrantedAuthority(authority))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);

        chain.doFilter(request, response);
    }
}