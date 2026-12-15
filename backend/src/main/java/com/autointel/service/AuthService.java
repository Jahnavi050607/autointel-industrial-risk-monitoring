package com.autointel.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.autointel.exception.ApiException;
import com.autointel.model.UserEntity;

@Service
public class AuthService {

    public static final List<String> ROLES = List.of("viewer", "operator", "manager", "admin");

    public static final Map<String, String> PERMISSIONS = new LinkedHashMap<>() {{
        put("viewer", "Read dashboards, risks, reports and use the assistant");
        put("operator", "Viewer + acknowledge alerts, add notes, update status");
        put("manager", "Operator + assign, escalate and resolve alerts, upload and refresh datasets, edit impact assumptions");
        put("admin", "Manager + manage users and roles");
    }};

    private final PasswordEncoder passwordEncoder;

    public AuthService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    public String hashPassword(String raw) {
        String truncated = raw.length() > 72 ? raw.substring(0, 72) : raw;
        return passwordEncoder.encode(truncated);
    }

    public boolean verifyPassword(String raw, String hashed) {
        if (raw == null || hashed == null) return false;
        String truncated = raw.length() > 72 ? raw.substring(0, 72) : raw;
        return passwordEncoder.matches(truncated, hashed);
    }

    public UserEntity currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserEntity user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in.");
        }
        return user;
    }

    public UserEntity requireRole(String minRole) {
        UserEntity user = currentUser();
        int userRank = ROLES.indexOf(user.getRole());
        int reqRank = ROLES.indexOf(minRole);
        if (userRank < reqRank) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "This action needs the " + minRole + " role or higher. Your role: " + user.getRole() + ".");
        }
        return user;
    }

    public Map<String, Object> userOut(UserEntity u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getId());
        map.put("full_name", u.getFullName());
        map.put("email", u.getEmail());
        map.put("role", u.getRole());
        map.put("department", u.getDepartment());
        map.put("is_active", u.isActive());
        map.put("created_at", u.getCreatedAt());
        return map;
    }
}
