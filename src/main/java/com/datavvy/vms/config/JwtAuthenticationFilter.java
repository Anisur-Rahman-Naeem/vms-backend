package com.datavvy.vms.config;

import com.datavvy.vms.controller.AuthenticationController;
import com.datavvy.vms.entity.AppUser;
import com.datavvy.vms.repository.AppUserRepository;
import com.datavvy.vms.service.JwtTokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class JwtAuthenticationFilter implements Filter {

    private final JwtTokenService jwtTokenService;
    private final AppUserRepository appUserRepository;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public JwtAuthenticationFilter(
            JwtTokenService jwtTokenService,
            AppUserRepository appUserRepository,
            ObjectMapper objectMapper,
            @Value("${vms.security.enabled:true}") boolean enabled
    ) {
        this.jwtTokenService = jwtTokenService;
        this.appUserRepository = appUserRepository;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        if (!enabled || shouldSkip(httpRequest)) {
            chain.doFilter(request, response);
            return;
        }

        String authorization = httpRequest.getHeader("Authorization");
        if (authorization == null
                || !authorization.regionMatches(true, 0, "Bearer ", 0, "Bearer ".length())) {
            writeUnauthorized(httpResponse, "Authentication token is required");
            return;
        }

        Long userId;
        try {
            String token = authorization.substring("Bearer ".length()).trim();
            if (token.isEmpty()) {
                writeUnauthorized(httpResponse, "Authentication token is required");
                return;
            }
            userId = jwtTokenService.getUserId(token);
        } catch (JwtException | IllegalArgumentException exception) {
            writeUnauthorized(httpResponse, "Authentication token is invalid or expired");
            return;
        }

        AppUser user = appUserRepository.findById(userId).orElse(null);
        if (user == null) {
            writeUnauthorized(httpResponse, "Authentication token is invalid or expired");
            return;
        }
        httpRequest.setAttribute(
                AuthenticationController.AUTHENTICATED_USER_ATTRIBUTE,
                user
        );
        chain.doFilter(request, response);
    }

    private boolean shouldSkip(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || !path.startsWith("/api/")
                || path.equals("/api/health")
                || path.equals("/api/auth/signup")
                || path.equals("/api/auth/signin");
    }

    private void writeUnauthorized(HttpServletResponse response, String message)
            throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", HttpServletResponse.SC_UNAUTHORIZED);
        body.put("error", "Unauthorized");
        body.put("message", message);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
