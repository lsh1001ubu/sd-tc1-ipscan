package com.sisdis.ipanalyzer.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sisdis.ipanalyzer.model.Analysis;
import com.sisdis.ipanalyzer.model.User;
import com.sisdis.ipanalyzer.repository.AnalysisRepository;
import com.sisdis.ipanalyzer.repository.UserRepository;
import com.sisdis.ipanalyzer.service.AnalysisService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class AnalysisWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionManager sessionManager;
    private final UserRepository userRepository;
    private final AnalysisRepository analysisRepository;
    private final AnalysisService analysisService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Use @Lazy on AnalysisService to avoid circular dependency since they reference each other
    public AnalysisWebSocketHandler(WebSocketSessionManager sessionManager, 
                                     UserRepository userRepository, 
                                     AnalysisRepository analysisRepository, 
                                     @Lazy AnalysisService analysisService) {
        this.sessionManager = sessionManager;
        this.userRepository = userRepository;
        this.analysisRepository = analysisRepository;
        this.analysisService = analysisService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessionManager.addSession(session);
        System.out.println("[WebSocket] Session opened: " + session.getId());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionManager.removeSession(session.getId());
        System.out.println("[WebSocket] Session closed: " + session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        Principal principal = session.getPrincipal();
        if (principal == null) {
            Map<String, String> err = new HashMap<>();
            err.put("type", "error");
            err.put("message", "No autenticado. Por favor inicia sesión.");
            sessionManager.sendTextMessage(session.getId(), err);
            return;
        }

        User user = userRepository.findByUsername(principal.getName()).orElse(null);
        if (user == null) {
            Map<String, String> err = new HashMap<>();
            err.put("type", "error");
            err.put("message", "Usuario no encontrado.");
            sessionManager.sendTextMessage(session.getId(), err);
            return;
        }

        // Parse payload: {"ips": ["8.8.8.8"], "types": ["PING", "GEOIP"]}
        Map<String, Object> payload = objectMapper.readValue(message.getPayload(), Map.class);
        List<String> ips = (List<String>) payload.get("ips");
        List<String> types = (List<String>) payload.get("types");

        if (ips == null || ips.isEmpty() || types == null || types.isEmpty()) {
            Map<String, String> err = new HashMap<>();
            err.put("type", "error");
            err.put("message", "Parámetros inválidos. IPs y tipos de análisis requeridos.");
            sessionManager.sendTextMessage(session.getId(), err);
            return;
        }

        for (String ip : ips) {
            String cleanIp = ip.trim();
            if (cleanIp.isEmpty()) continue;

            for (String type : types) {
                // 1. Save Pending Analysis in Database
                Analysis analysis = Analysis.builder()
                        .user(user)
                        .ipAddress(cleanIp)
                        .analysisType(type.toUpperCase())
                        .status("PENDING")
                        .result("Esperando ejecución...")
                        .build();

                analysisRepository.save(analysis);

                // 2. Broadcast Pending Status to client
                Map<String, Object> update = new HashMap<>();
                update.put("type", "update");
                update.put("analysisId", analysis.getId());
                update.put("ip", cleanIp);
                update.put("analysisType", type.toUpperCase());
                update.put("status", "PENDING");
                sessionManager.sendTextMessage(session.getId(), update);

                // 3. Trigger Async execution
                analysisService.runAnalysis(analysis.getId(), session.getId());
            }
        }
    }
}
