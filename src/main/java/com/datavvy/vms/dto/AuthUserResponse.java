package com.datavvy.vms.dto;

import com.datavvy.vms.entity.AppUser;

public class AuthUserResponse {

    private Long id;
    private String name;
    private String email;
    private String role;

    public static AuthUserResponse fromEntity(AppUser user) {
        AuthUserResponse response = new AuthUserResponse();
        response.id = user.getId();
        response.name = user.getName();
        response.email = user.getEmail();
        response.role = user.getRole();
        return response;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
}
