package com.sisdis.ipanalyzer.controller;

import com.sisdis.ipanalyzer.dto.RegisterRequest;
import com.sisdis.ipanalyzer.dto.UserResponse;
import com.sisdis.ipanalyzer.model.PlanPagos;
import com.sisdis.ipanalyzer.model.Role;
import com.sisdis.ipanalyzer.model.User;
import com.sisdis.ipanalyzer.repository.PlanPagosRepository;
import com.sisdis.ipanalyzer.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    private final UserRepository userRepository;
    private final PlanPagosRepository planRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthRestController(UserRepository userRepository, PlanPagosRepository planRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.planRepository = planRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "El nombre de usuario ya existe.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "El correo electrónico ya está registrado.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        // Load plan
        PlanPagos plan = null;
        if (request.getPlanId() != null) {
            plan = planRepository.findById(request.getPlanId()).orElse(null);
        }

        if (plan == null) {
            // Assign first plan (Basic/Free) or find a free one
            plan = planRepository.findByName("Plan Básico (Gratuito)")
                    .orElse(planRepository.findAll().stream().findFirst().orElse(null));
        }

        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .email(request.getEmail())
                .role(Role.ROLE_USER)
                .plan(plan)
                .enabled(true)
                .build();

        userRepository.save(user);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Usuario registrado correctamente.");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/status")
    public ResponseEntity<?> getAuthStatus(Principal principal, Authentication authentication) {
        Map<String, Object> status = new HashMap<>();
        if (principal == null || authentication == null) {
            status.put("authenticated", false);
            return ResponseEntity.ok(status);
        }

        User user = userRepository.findByUsername(principal.getName()).orElse(null);
        if (user == null) {
            status.put("authenticated", false);
            return ResponseEntity.ok(status);
        }

        UserResponse userResponse = UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole().name())
                .planName(user.getPlan() != null ? user.getPlan().getName() : "Sin Plan")
                .planPrice(user.getPlan() != null ? user.getPlan().getPrice() : 0.0)
                .maxAnalyses(user.getPlan() != null ? user.getPlan().getMaxAnalysesPerMonth() : 0)
                .build();

        status.put("authenticated", true);
        status.put("user", userResponse);
        return ResponseEntity.ok(status);
    }
}
