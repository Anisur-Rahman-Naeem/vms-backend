package com.datavvy.vms.service;

import com.datavvy.vms.dto.AuthUserResponse;
import com.datavvy.vms.dto.SignInRequest;
import com.datavvy.vms.dto.SignInResponse;
import com.datavvy.vms.dto.SignUpRequest;
import com.datavvy.vms.entity.AppUser;
import com.datavvy.vms.exception.EmailAlreadyRegisteredException;
import com.datavvy.vms.exception.InvalidCredentialsException;
import com.datavvy.vms.repository.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthenticationService {

    private static final String SIGNUP_ROLE = "ADMIN";

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtTokenService jwtTokenService;

    public AuthenticationService(
            AppUserRepository appUserRepository,
            JwtTokenService jwtTokenService
    ) {
        this.appUserRepository = appUserRepository;
        this.jwtTokenService = jwtTokenService;
    }

    @Transactional
    public AuthUserResponse signUp(SignUpRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be no longer than 72 bytes");
        }
        if (appUserRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        AppUser user = new AppUser(
                request.getName().trim(),
                email,
                passwordEncoder.encode(request.getPassword()),
                SIGNUP_ROLE
        );
        try {
            return AuthUserResponse.fromEntity(appUserRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }
    }

    @Transactional(readOnly = true)
    public SignInResponse signIn(SignInRequest request) {
        if (request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidCredentialsException();
        }
        AppUser user = appUserRepository.findByEmail(normalizeEmail(request.getEmail()))
                .filter(account -> passwordEncoder.matches(
                        request.getPassword(),
                        account.getPasswordHash()
                ))
                .orElseThrow(InvalidCredentialsException::new);
        return new SignInResponse(
                jwtTokenService.issueToken(user),
                jwtTokenService.getExpirationMillis(),
                AuthUserResponse.fromEntity(user)
        );
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getUser(Long id) {
        return appUserRepository.findById(id)
                .map(AuthUserResponse::fromEntity)
                .orElseThrow(InvalidCredentialsException::new);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
