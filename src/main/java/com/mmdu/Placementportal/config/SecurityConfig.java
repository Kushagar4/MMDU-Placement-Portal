package com.mmdu.Placementportal.config;

import com.mmdu.Placementportal.security.JwtFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final UserDetailsService userDetailsService;
    private final JwtFilter          jwtFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(4);
    }

    @Bean
    public BCryptPasswordEncoder bCryptPasswordEncoder() {
        return (BCryptPasswordEncoder) passwordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    // ✅ Android ke ApiAuthController ke liye
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public AuthenticationSuccessHandler successHandler() {
        return (HttpServletRequest req,
                HttpServletResponse res,
                Authentication auth) -> {
            String role = auth.getAuthorities()
                    .iterator().next().getAuthority();
            switch (role) {
                case "ROLE_SUPERADMIN" -> res.sendRedirect("/superadmin/dashboard");
                case "ROLE_ADMIN"      -> res.sendRedirect("/admin/dashboard");
                case "ROLE_STUDENT"    -> res.sendRedirect("/student/dashboard");
                default                -> res.sendRedirect("/login?error=true");
            }
        };
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        // ── Public ────────────────────────────────────
                        .requestMatchers(
                                "/login", "/css/**", "/js/**",
                                "/images/**", "/setup/superadmin"
                        ).permitAll()

                        // ── API endpoints (JWT) ───────────────────────
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/api/student/**")
                        .hasAuthority("ROLE_STUDENT")
                        .requestMatchers("/api/admin/**")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_SUPERADMIN")
                        .requestMatchers("/api/superadmin/**")
                        .hasAuthority("ROLE_SUPERADMIN")

                        // ── Web portal (Session) ──────────────────────
                        .requestMatchers("/superadmin/**")
                        .hasAuthority("ROLE_SUPERADMIN")
                        .requestMatchers("/admin/**")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_SUPERADMIN")
                        .requestMatchers("/student/**")
                        .hasAuthority("ROLE_STUDENT")
                        .anyRequest().authenticated()
                )

                // ✅ JWT filter add — web portal affect nahi hoga
                .addFilterBefore(jwtFilter,
                        UsernamePasswordAuthenticationFilter.class)

                // ── Web portal login (unchanged) ──────────────────
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("username")
                        .passwordParameter("password")
                        .successHandler(successHandler())
                        .failureUrl("/login?error=true")
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                .authenticationProvider(authenticationProvider());

        return http.build();
    }
}