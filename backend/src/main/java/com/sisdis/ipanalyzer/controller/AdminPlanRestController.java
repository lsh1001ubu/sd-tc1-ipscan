package com.sisdis.ipanalyzer.controller;

import com.sisdis.ipanalyzer.model.PlanPagos;
import com.sisdis.ipanalyzer.repository.PlanPagosRepository;
import com.sisdis.ipanalyzer.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/plans")
public class AdminPlanRestController {

    private final PlanPagosRepository planRepository;
    private final UserRepository userRepository;

    public AdminPlanRestController(PlanPagosRepository planRepository, UserRepository userRepository) {
        this.planRepository = planRepository;
        this.userRepository = userRepository;
    }

    @GetMapping
    public ResponseEntity<List<PlanPagos>> getAllPlans() {
        return ResponseEntity.ok(planRepository.findAll());
    }

    @PostMapping
    public ResponseEntity<?> createPlan(@RequestBody PlanPagos plan) {
        if (planRepository.existsByName(plan.getName())) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Ya existe un plan con el nombre: " + plan.getName());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }
        PlanPagos saved = planRepository.save(plan);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updatePlan(@PathVariable Long id, @RequestBody PlanPagos updatedPlan) {
        PlanPagos existing = planRepository.findById(id).orElse(null);
        if (existing == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Plan no encontrado.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
        }

        // Check if updating to a name that already exists
        if (!existing.getName().equalsIgnoreCase(updatedPlan.getName()) && 
            planRepository.existsByName(updatedPlan.getName())) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Ya existe un plan con el nombre: " + updatedPlan.getName());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        existing.setName(updatedPlan.getName());
        existing.setPrice(updatedPlan.getPrice());
        existing.setDescription(updatedPlan.getDescription());
        existing.setMaxAnalysesPerMonth(updatedPlan.getMaxAnalysesPerMonth());

        PlanPagos saved = planRepository.save(existing);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletePlan(@PathVariable Long id) {
        PlanPagos plan = planRepository.findById(id).orElse(null);
        if (plan == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Plan no encontrado.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
        }

        // Prevent deleting plan if users are assigned to it
        long usersWithPlan = userRepository.findAll().stream()
                .filter(u -> u.getPlan() != null && u.getPlan().getId().equals(id))
                .count();

        if (usersWithPlan > 0) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "No se puede eliminar el plan porque hay " + usersWithPlan + " usuarios asignados a él.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        // Prevent deleting the default basic plan if it's needed
        if (plan.getName().equalsIgnoreCase("Plan Básico (Gratuito)")) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "No se puede eliminar el Plan Básico predeterminado.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        planRepository.delete(plan);
        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Plan eliminado correctamente.");
        return ResponseEntity.ok(res);
    }
}
