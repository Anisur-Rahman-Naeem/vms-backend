package com.datavvy.vms.dto;

public class SignInResponse {

    private final String token;
    private final String tokenType = "Bearer";
    private final long expiresIn;
    private final AuthUserResponse user;

    public SignInResponse(String token, long expiresIn, AuthUserResponse user) {
        this.token = token;
        this.expiresIn = expiresIn;
        this.user = user;
    }

    public String getToken() { return token; }
    public String getTokenType() { return tokenType; }
    public long getExpiresIn() { return expiresIn; }
    public AuthUserResponse getUser() { return user; }
}
