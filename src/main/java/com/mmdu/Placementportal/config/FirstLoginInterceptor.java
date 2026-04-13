package com.mmdu.Placementportal.config;

import com.mmdu.Placementportal.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class FirstLoginInterceptor implements HandlerInterceptor {

    private final UserRepository userRepository;

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {

        Authentication auth = SecurityContextHolder
                .getContext().getAuthentication();

        // Not authenticated — skip
        if (auth == null || !auth.isAuthenticated()
                || "anonymousUser".equals(auth.getPrincipal())) {
            return true;
        }

        // Check firstLogin
        var userOpt = userRepository.findByUsername(auth.getName());
        if (userOpt.isEmpty() || !userOpt.get().isFirstLogin()) {
            return true; // not first login — allow everything
        }

        // firstLogin = true — redirect to appropriate page
        var user = userOpt.get();
        String redirectUrl = switch (user.getRole().name()) {
            case "ROLE_STUDENT"    -> "/student/change-password-first";
            case "ROLE_ADMIN"      -> "/admin/settings";
            case "ROLE_SUPERADMIN" -> "/superadmin/settings";
            default                -> "/login";
        };

        response.sendRedirect(redirectUrl);
        return false;
    }
}