package com.sisdis.ipanalyzer.controller;

import com.sisdis.ipanalyzer.dto.UserResponse;
import com.sisdis.ipanalyzer.model.PlanPagos;
import com.sisdis.ipanalyzer.model.Role;
import com.sisdis.ipanalyzer.model.User;
import com.sisdis.ipanalyzer.repository.PlanPagosRepository;
import com.sisdis.ipanalyzer.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserRestController {

    private final UserRepository userRepository;
    private final PlanPagosRepository planRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserRestController(UserRepository userRepository, PlanPagosRepository planRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.planRepository = planRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        List<UserResponse> list = userRepository.findAll().stream()
                .map(u -> UserResponse.builder()
                        .id(u.getId())
                        .username(u.getUsername())
                        .email(u.getEmail())
                        .role(u.getRole().name())
                        .planName(u.getPlan() != null ? u.getPlan().getName() : "Sin Plan")
                        .planPrice(u.getPlan() != null ? u.getPlan().getPrice() : 0.0)
                        .maxAnalyses(u.getPlan() != null ? u.getPlan().getMaxAnalysesPerMonth() : 0)
                        .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @PostMapping
    public ResponseEntity<?> createUser(@RequestBody Map<String, Object> body) {
        String username = (String) body.get("username");
        String email = (String) body.get("email");
        String password = (String) body.get("password");
        String roleStr = (String) body.get("role");
        Number planIdNum = (Number) body.get("planId");

        if (userRepository.existsByUsername(username)) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "El nombre de usuario ya existe.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        if (userRepository.existsByEmail(email)) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "El correo electrónico ya está registrado.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        PlanPagos plan = null;
        if (planIdNum != null) {
            plan = planRepository.findById(planIdNum.longValue()).orElse(null);
        }
        if (plan == null) {
            plan = planRepository.findByName("Plan Básico (Gratuito)")
                    .orElse(planRepository.findAll().stream().findFirst().orElse(null));
        }

        Role role = Role.ROLE_USER;
        if (roleStr != null && roleStr.equalsIgnoreCase("ROLE_ADMIN")) {
            role = Role.ROLE_ADMIN;
        }

        User user = User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(role)
                .plan(plan)
                .enabled(true)
                .build();

        userRepository.save(user);

        return ResponseEntity.status(HttpStatus.CREATED).body(
                UserResponse.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .role(user.getRole().name())
                        .planName(user.getPlan().getName())
                        .planPrice(user.getPlan().getPrice())
                        .maxAnalyses(user.getPlan().getMaxAnalysesPerMonth())
                        .build()
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateUser(@PathVariable Long id, @RequestBody Map<String, Object> body, Principal principal) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Usuario no encontrado.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
        }

        String username = (String) body.get("username");
        String email = (String) body.get("email");
        String password = (String) body.get("password");
        String roleStr = (String) body.get("role");
        Number planIdNum = (Number) body.get("planId");
        Boolean enabled = (Boolean) body.get("enabled");

        // Verify changes are not duplicate
        if (username != null && !username.equalsIgnoreCase(user.getUsername()) && userRepository.existsByUsername(username)) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "El nombre de usuario ya existe.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        if (email != null && !email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmail(email)) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "El correo electrónico ya está registrado.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        if (username != null) user.setUsername(username);
        if (email != null) user.setEmail(email);
        if (password != null && !password.trim().isEmpty()) {
            user.setPassword(passwordEncoder.encode(password));
        }

        if (roleStr != null) {
            // Prevent self-demotion from Admin to User
            if (user.getUsername().equals(principal.getName()) && !roleStr.equalsIgnoreCase("ROLE_ADMIN")) {
                Map<String, String> err = new HashMap<>();
                err.put("message", "No puedes cambiar tu propio rol de administrador.");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
            }
            user.setRole(roleStr.equalsIgnoreCase("ROLE_ADMIN") ? Role.ROLE_ADMIN : Role.ROLE_USER);
        }

        if (planIdNum != null) {
            PlanPagos plan = planRepository.findById(planIdNum.longValue()).orElse(null);
            if (plan != null) {
                user.setPlan(plan);
            }
        }

        if (enabled != null) {
            // Prevent disabling oneself
            if (user.getUsername().equals(principal.getName()) && !enabled) {
                Map<String, String> err = new HashMap<>();
                err.put("message", "No puedes desactivar tu propia cuenta.");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
            }
            user.setEnabled(enabled);
        }

        userRepository.save(user);

        return ResponseEntity.ok(
                UserResponse.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .role(user.getRole().name())
                        .planName(user.getPlan().getName())
                        .planPrice(user.getPlan().getPrice())
                        .maxAnalyses(user.getPlan().getMaxAnalysesPerMonth())
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id, Principal principal) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Usuario no encontrado.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
        }

        // Prevent self-deletion
        if (user.getUsername().equals(principal.getName())) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "No puedes eliminar tu propia cuenta.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        userRepository.delete(user);
        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Usuario eliminado correctamente.");
        return ResponseEntity.ok(res);
    }
}
