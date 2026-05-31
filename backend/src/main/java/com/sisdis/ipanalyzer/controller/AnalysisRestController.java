package com.sisdis.ipanalyzer.controller;

import com.sisdis.ipanalyzer.config.RabbitMQConfig;
import com.sisdis.ipanalyzer.model.Analysis;
import com.sisdis.ipanalyzer.model.User;
import com.sisdis.ipanalyzer.repository.AnalysisRepository;
import com.sisdis.ipanalyzer.repository.UserRepository;
import com.sisdis.ipanalyzer.websocket.WebSocketSessionManager;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisRestController {

    private final AnalysisRepository analysisRepository;
    private final UserRepository userRepository;
    private final RabbitTemplate rabbitTemplate;
    private final WebSocketSessionManager sessionManager;

    public AnalysisRestController(AnalysisRepository analysisRepository, 
                                  UserRepository userRepository,
                                  RabbitTemplate rabbitTemplate,
                                  WebSocketSessionManager sessionManager) {
        this.analysisRepository = analysisRepository;
        this.userRepository = userRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.sessionManager = sessionManager;
    }

    @GetMapping("/history")
    public ResponseEntity<?> getUserHistory(Principal principal) {
        if (principal == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "No autenticado.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(err);
        }

        User user = userRepository.findByUsername(principal.getName()).orElse(null);
        if (user == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Usuario no encontrado.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
        }

        List<Analysis> list = analysisRepository.findByUserOrderByCreatedAtDesc(user);
        return ResponseEntity.ok(list);
    }

    @PostMapping("/{id}/llm")
    public ResponseEntity<?> requestLLMAnalysis(@PathVariable Long id, Principal principal) {
        if (principal == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "No autenticado.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(err);
        }

        User user = userRepository.findByUsername(principal.getName()).orElse(null);
        if (user == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Usuario no encontrado.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
        }

        Analysis analysis = analysisRepository.findById(id).orElse(null);
        if (analysis == null) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Análisis no encontrado.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(err);
        }

        // Verify ownership (or admin permission)
        boolean isAdmin = user.getRole() == com.sisdis.ipanalyzer.model.Role.ROLE_ADMIN;
        if (!analysis.getUser().getId().equals(user.getId()) && !isAdmin) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Acceso denegado. Este análisis pertenece a otro usuario.");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(err);
        }

        // Must be completed scan
        if (!"COMPLETED".equals(analysis.getStatus())) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "No se puede analizar con LLM un escaneo que no esté completado.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        // Prevent duplicate concurrent requests
        if ("PENDING".equals(analysis.getLlmStatus()) || "RUNNING".equals(analysis.getLlmStatus())) {
            Map<String, String> err = new HashMap<>();
            err.put("message", "Ya existe una consulta activa al LLM para este análisis.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }

        // Update status to PENDING
        analysis.setLlmStatus("PENDING");
        analysis.setLlmResult("Esperando respuesta del LLM...");
        analysisRepository.save(analysis);

        // Queue to RabbitMQ
        rabbitTemplate.convertAndSend(RabbitMQConfig.LLM_EXCHANGE, RabbitMQConfig.LLM_ROUTING_KEY, id.toString());

        // Notify client via websocket broadcast
        Map<String, Object> runningUpdate = new HashMap<>();
        runningUpdate.put("type", "llm_update");
        runningUpdate.put("analysisId", id);
        runningUpdate.put("llmStatus", "PENDING");
        runningUpdate.put("llmResult", "Esperando respuesta del LLM...");
        sessionManager.broadcastMessage(runningUpdate);

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Consulta encolada en RabbitMQ para evaluación con Gemini.");
        res.put("llmStatus", "PENDING");
        return ResponseEntity.ok(res);
    }
}
