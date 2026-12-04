package com.datavvy.vms.controller;

import com.datavvy.vms.dto.AuthUserResponse;
import com.datavvy.vms.dto.SignInRequest;
import com.datavvy.vms.dto.SignInResponse;
import com.datavvy.vms.dto.SignUpRequest;
import com.datavvy.vms.entity.AppUser;
import com.datavvy.vms.service.AuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    public static final String AUTHENTICATED_USER_ATTRIBUTE = "vms.authenticatedUser";

    private final AuthenticationService authenticationService;

    public AuthenticationController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthUserResponse> signUp(@Valid @RequestBody SignUpRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authenticationService.signUp(request));
    }

    @PostMapping("/signin")
    public ResponseEntity<SignInResponse> signIn(@Valid @RequestBody SignInRequest request) {
        return ResponseEntity.ok(authenticationService.signIn(request));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthUserResponse> getCurrentUser(HttpServletRequest request) {
        AppUser user = (AppUser) request.getAttribute(AUTHENTICATED_USER_ATTRIBUTE);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(authenticationService.getUser(user.getId()));
    }
}
