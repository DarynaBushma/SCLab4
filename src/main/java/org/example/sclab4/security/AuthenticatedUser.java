package org.example.sclab4.security;

import java.util.List;

public record AuthenticatedUser(Long userId, String username, List<String> roles) {

    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole("admin");
    }

    public boolean isAuditor() {
        return hasRole("auditor");
    }
}
