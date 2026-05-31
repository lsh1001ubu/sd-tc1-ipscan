package com.sisdis.ipanalyzer.controller;

import com.sisdis.ipanalyzer.model.PlanPagos;
import com.sisdis.ipanalyzer.repository.PlanPagosRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicRestController {

    private final PlanPagosRepository planRepository;

    public PublicRestController(PlanPagosRepository planRepository) {
        this.planRepository = planRepository;
    }

    @GetMapping("/plans")
    public ResponseEntity<List<PlanPagos>> getPublicPlans() {
        return ResponseEntity.ok(planRepository.findAll());
    }
}
