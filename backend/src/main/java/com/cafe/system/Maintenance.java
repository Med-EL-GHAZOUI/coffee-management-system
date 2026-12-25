package com.cafe.system;

import com.cafe.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** En mode maintenance, seul le super administrateur utilise l'application. */
@Configuration
@RequiredArgsConstructor
public class Maintenance implements WebMvcConfigurer {
    private final AppSettings settings;

    public static ApiException inProgress() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Maintenance en cours, réessayez plus tard");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                Authentication user = SecurityContextHolder.getContext().getAuthentication();
                boolean superAdmin = user != null && user.getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equals(AppSettings.SYSTEM));
                if (!superAdmin && settings.maintenance()) {
                    throw inProgress();
                }
                return true;
            }
        }).addPathPatterns("/api/**").excludePathPatterns("/api/auth/**", "/api/health");
    }
}
