package com.sisdis.ipanalyzer.service;

import com.sisdis.ipanalyzer.config.RabbitMQConfig;
import com.sisdis.ipanalyzer.model.Analysis;
import com.sisdis.ipanalyzer.repository.AnalysisRepository;
import com.sisdis.ipanalyzer.repository.SystemSettingRepository;
import com.sisdis.ipanalyzer.websocket.WebSocketSessionManager;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LLMAnalysisConsumer {

    private final AnalysisRepository analysisRepository;
    private final SystemSettingRepository systemSettingRepository;
    private final WebSocketSessionManager sessionManager;
    private final RestTemplate restTemplate = new RestTemplate();

    public LLMAnalysisConsumer(AnalysisRepository analysisRepository,
            SystemSettingRepository systemSettingRepository,
            WebSocketSessionManager sessionManager) {
        this.analysisRepository = analysisRepository;
        this.systemSettingRepository = systemSettingRepository;
        this.sessionManager = sessionManager;
    }

    @RabbitListener(queues = RabbitMQConfig.LLM_QUEUE)
    public void consumeLLMRequest(String message) {
        System.out.println("[LLMConsumer] Received queue message for Analysis ID: " + message);
        Long analysisId;
        try {
            analysisId = Long.parseLong(message);
        } catch (NumberFormatException e) {
            System.err.println("[LLMConsumer] Invalid Analysis ID in queue: " + message);
            return;
        }

        Analysis analysis = analysisRepository.findById(analysisId).orElse(null);
        if (analysis == null) {
            System.err.println("[LLMConsumer] Analysis record not found for ID: " + analysisId);
            return;
        }

        // Retrieve the Gemini API Key
        String apiKey = systemSettingRepository.findById("GEMINI_API_KEY")
                .map(setting -> setting.getSettingValue())
                .orElse("")
                .trim();

        if (apiKey.isEmpty()) {
            System.err.println("[LLMConsumer] Gemini API Key is missing. Aborting LLM analysis.");
            updateAndBroadcastLLM(analysis, "FAILED",
                    "Error: No se ha configurado la clave de la API de Gemini en la Consola de Administración.");
            return;
        }

        // Mark status as RUNNING
        updateAndBroadcastLLM(analysis, "RUNNING", "Analizando los resultados del diagnóstico con Google Gemini...");

        try {
            // Construct prompt incorporating all audit context
            String promptText = String.format(
                    "Eres un experto en ciberseguridad, redes y sistemas de direccionamiento IP.\n" +
                            "A continuación tienes los resultados detallados de una auditoría realizada a la dirección IP o dominio: %s\n"
                            +
                            "Tipo de Análisis: %s\n" +
                            "Resultado Obtenido:\n%s\n\n" +
                            "Por favor, analiza detalladamente esta salida técnica. Proporciona una explicación comprensible en español de lo que significa este resultado, "
                            +
                            "identifica cualquier posible riesgo de seguridad, reputación o red, y sugiere recomendaciones o mejores prácticas técnicas pertinentes.\n"
                            +
                            "Sé riguroso, formal y preciso en tu análisis.",
                    analysis.getIpAddress(),
                    analysis.getAnalysisType(),
                    analysis.getResult());

            // Prepare REST request to Google Gemini API (gemini-3-flash-preview model)
            String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3-flash-preview:generateContent?key="
                    + apiKey;

            // Structure: { "contents": [ { "parts": [ { "text": promptText } ] } ] }
            Map<String, Object> textPart = new HashMap<>();
            textPart.put("text", promptText);

            Map<String, Object> partContainer = new HashMap<>();
            partContainer.put("parts", List.of(textPart));

            Map<String, Object> payload = new HashMap<>();
            payload.put("contents", List.of(partContainer));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(payload, headers);

            System.out.println("[LLMConsumer] Calling Google Gemini API...");
            ResponseEntity<Map> responseEntity = restTemplate.postForEntity(url, requestEntity, Map.class);
            Map<?, ?> responseBody = responseEntity.getBody();

            if (responseBody != null && responseBody.containsKey("candidates")) {
                List<?> candidates = (List<?>) responseBody.get("candidates");
                if (!candidates.isEmpty()) {
                    Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);
                    Map<?, ?> content = (Map<?, ?>) candidate.get("content");
                    List<?> parts = (List<?>) content.get("parts");
                    if (!parts.isEmpty()) {
                        Map<?, ?> part = (Map<?, ?>) parts.get(0);
                        String answer = (String) part.get("text");

                        updateAndBroadcastLLM(analysis, "COMPLETED", answer);
                        System.out.println("[LLMConsumer] Gemini evaluation completed for Analysis " + analysisId);
                        return;
                    }
                }
            }

            // Fallback for unexpected format
            updateAndBroadcastLLM(analysis, "FAILED",
                    "Error: La API de Gemini devolvió una respuesta con formato inesperado.");
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("[LLMConsumer] Exception during Gemini API call: " + e.getMessage());
            updateAndBroadcastLLM(analysis, "FAILED", "Error en la consulta a la API de Gemini: " + e.getMessage());
        }
    }

    private void updateAndBroadcastLLM(Analysis analysis, String status, String result) {
        analysis.setLlmStatus(status);
        analysis.setLlmResult(result);
        analysisRepository.save(analysis);

        Map<String, Object> update = new HashMap<>();
        update.put("type", "llm_update");
        update.put("analysisId", analysis.getId());
        update.put("llmStatus", status);
        update.put("llmResult", result);
        update.put("ip", analysis.getIpAddress());
        update.put("analysisType", analysis.getAnalysisType());
        sessionManager.broadcastMessage(update);
    }
}
