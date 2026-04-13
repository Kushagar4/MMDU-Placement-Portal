package com.mmdu.Placementportal.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final FirstLoginInterceptor firstLoginInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(firstLoginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/login",
                        "/login/**",
                        "/logout",
                        "/logout/**",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/setup/**",
                        "/admin/settings",
                        "/admin/settings/**",
                        "/superadmin/settings",
                        "/superadmin/settings/**",
                        "/student/change-password-first",
                        "/student/change-password-first/**"
                );
    }
}