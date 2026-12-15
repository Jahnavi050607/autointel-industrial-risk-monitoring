package com.autointel.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.autointel.config.JwtService;
import com.autointel.exception.ApiException;
import com.autointel.model.UserEntity;
import com.autointel.repository.UserRepository;
import com.autointel.service.AuthService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record SignupRequest(
            @NotBlank @Size(min = 2, max = 120) String full_name,
            @NotBlank @Size(min = 5, max = 200) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @Size(max = 80) String department
    ) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record UserUpdateRequest(String role, Boolean is_active, @Size(min = 8, max = 128) String password) {}

    private final UserRepository userRepo;
    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(UserRepository userRepo, AuthService authService, JwtService jwtService) {
        this.userRepo = userRepo;
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/signup")
    public ResponseEntity<Map<String, Object>> signup(@Valid @RequestBody SignupRequest body) {
        String email = body.email().trim().toLowerCase();
        int at = email.indexOf('@');
        if (at < 1 || !email.substring(at + 1).contains(".")) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Enter a valid email address");
        }
        if (!hasLetterAndDigit(body.password())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Password needs at least one letter and one number");
        }
        if (userRepo.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        boolean first = userRepo.count() == 0;
        UserEntity u = new UserEntity();
        u.setFullName(body.full_name().trim());
        u.setEmail(email);
        u.setPasswordHash(authService.hashPassword(body.password()));
        u.setDepartment(body.department() != null && !body.department().isBlank() ? body.department().trim() : null);
        u.setRole(first ? "admin" : "operator");
        u = userRepo.save(u);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("token", jwtService.createToken(u));
        out.put("user", authService.userOut(u));
        out.put("first_user", first);
        return ResponseEntity.status(HttpStatus.CREATED).body(out);
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest body) {
        String email = body.email().trim().toLowerCase();
        UserEntity u = userRepo.findByEmail(email).orElse(null);
        if (u == null || !authService.verifyPassword(body.password(), u.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Incorrect email or password.");
        }
        if (!u.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account is disabled. Ask an admin.");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("token", jwtService.createToken(u));
        out.put("user", authService.userOut(u));
        return out;
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        return authService.userOut(authService.currentUser());
    }

    @GetMapping("/roles")
    public List<Map<String, Object>> roles() {
        return AuthService.ROLES.stream()
                .map(r -> Map.<String, Object>of("role", r, "permissions", AuthService.PERMISSIONS.get(r)))
                .toList();
    }

    @GetMapping("/users")
    public List<Map<String, Object>> users() {
        authService.requireRole("admin");
        return userRepo.findAllByOrderByIdAsc().stream().map(authService::userOut).toList();
    }

    @PatchMapping("/users/{userId}")
    public Map<String, Object> updateUser(@PathVariable Long userId, @Valid @RequestBody UserUpdateRequest body) {
        UserEntity admin = authService.requireRole("admin");
        UserEntity u = userRepo.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        if (body.role() != null) {
            if (!AuthService.ROLES.contains(body.role())) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Role must be one of " + AuthService.ROLES + ".");
            }
            if (u.getId().equals(admin.getId()) && !"admin".equals(body.role())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot remove your own admin role.");
            }
            u.setRole(body.role());
        }
        if (body.is_active() != null) {
            if (u.getId().equals(admin.getId()) && !body.is_active()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot disable your own account.");
            }
            u.setActive(body.is_active());
        }
        if (body.password() != null) {
            if (!hasLetterAndDigit(body.password())) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Password needs at least one letter and one number.");
            }
            u.setPasswordHash(authService.hashPassword(body.password()));
        }
        u = userRepo.save(u);
        return authService.userOut(u);
    }

    private boolean hasLetterAndDigit(String pw) {
        boolean hasL = false, hasD = false;
        for (char c : pw.toCharArray()) {
            if (Character.isLetter(c)) hasL = true;
            if (Character.isDigit(c)) hasD = true;
        }
        return hasL && hasD;
    }
}
