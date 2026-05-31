package com.sisdis.ipanalyzer.service;

import com.sisdis.ipanalyzer.model.Analysis;
import com.sisdis.ipanalyzer.repository.AnalysisRepository;
import com.sisdis.ipanalyzer.websocket.WebSocketSessionManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
public class AnalysisService {

    private final AnalysisRepository analysisRepository;
    private final GeoIPService geoIPService;
    private final WebSocketSessionManager sessionManager;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${analyzer.service.url}")
    private String analyzerUrl;

    public AnalysisService(AnalysisRepository analysisRepository,
            GeoIPService geoIPService,
            WebSocketSessionManager sessionManager) {
        this.analysisRepository = analysisRepository;
        this.geoIPService = geoIPService;
        this.sessionManager = sessionManager;
    }

    @Async
    public void runAnalysis(Long analysisId, String sessionId) {
        Analysis analysis = analysisRepository.findById(analysisId).orElse(null);
        if (analysis == null)
            return;

        // Mark status as RUNNING in database and notify client
        analysis.setStatus("RUNNING");
        analysis.setResult("Obteniendo información...");
        analysisRepository.save(analysis);

        Map<String, Object> runningUpdate = new HashMap<>();
        runningUpdate.put("type", "update");
        runningUpdate.put("analysisId", analysisId);
        runningUpdate.put("ip", analysis.getIpAddress());
        runningUpdate.put("analysisType", analysis.getAnalysisType());
        runningUpdate.put("status", "RUNNING");
        sessionManager.sendTextMessage(sessionId, runningUpdate);

        String resultText = "";
        String finalStatus = "COMPLETED";

        try {
            String type = analysis.getAnalysisType().toUpperCase();
            String ip = analysis.getIpAddress();

            switch (type) {
                case "GEOIP":
                    Map<String, String> geo = geoIPService.getGeoAndAsnInfo(ip);
                    resultText = String.format(
                            "--- GEOLOCALIZACIÓN ---\n" +
                                    "País: %s (%s)\n" +
                                    "Región: %s\n" +
                                    "Ciudad: %s\n" +
                                    "Coordenadas: Lat %s, Lon %s\n" +
                                    "Zona Horaria: %s\n" +
                                    "Proveedor: %s",
                            geo.get("country"), geo.get("countryCode"),
                            geo.get("region"), geo.get("city"),
                            geo.get("latitude"), geo.get("longitude"),
                            geo.get("timezone"), geo.get("provider"));
                    break;

                case "ASN":
                    Map<String, String> asnInfo = geoIPService.getGeoAndAsnInfo(ip);
                    resultText = String.format(
                            "--- ASN E ISP ---\n" +
                                    "Número de ASN: %s\n" +
                                    "Proveedor de Internet: %s\n" +
                                    "Organización: %s",
                            asnInfo.get("asn"),
                            asnInfo.get("isp"),
                            asnInfo.get("org"));
                    break;

                case "PING":
                case "TRACEROUTE":
                case "WHOIS":
                case "NMAP":
                    // Call the secure command execution container
                    String commandType = type.toLowerCase();
                    String requestUrl = String.format("%s/execute?type=%s&target=%s", analyzerUrl, commandType, ip);

                    System.out.println("[AnalysisService] Calling Analizador: " + requestUrl);
                    Map<?, ?> response = restTemplate.getForObject(requestUrl, Map.class);

                    if (response != null) {
                        if ("success".equals(response.get("status"))) {
                            resultText = (String) response.get("stdout");
                            if (resultText == null || resultText.trim().isEmpty()) {
                                resultText = (String) response.get("stderr");
                            }
                        } else {
                            String err = (String) response.get("error");
                            if (err == null || err.trim().isEmpty()) {
                                err = (String) response.get("stderr");
                            }
                            if (err == null || err.trim().isEmpty()) {
                                err = (String) response.get("stdout");
                            }
                            if (err == null || err.trim().isEmpty()) {
                                err = "Causa desconocida (código de salida: " + response.get("exit_code") + ")";
                            }
                            resultText = "Error en la ejecución:\n" + err;
                            finalStatus = "FAILED";
                        }
                    } else {
                        resultText = "Sin respuesta del contenedor analizador.";
                        finalStatus = "FAILED";
                    }
                    break;

                default:
                    resultText = "Tipo de análisis no soportado: " + type;
                    finalStatus = "FAILED";
            }
        } catch (Exception e) {
            e.printStackTrace();
            resultText = "Excepción durante la ejecución: " + e.getMessage();
            finalStatus = "FAILED";
        }

        // Save final status in Database
        analysis.setStatus(finalStatus);
        analysis.setResult(resultText);
        analysisRepository.save(analysis);

        // Send final result to client
        Map<String, Object> finalUpdate = new HashMap<>();
        finalUpdate.put("type", "result");
        finalUpdate.put("analysisId", analysisId);
        finalUpdate.put("ip", analysis.getIpAddress());
        finalUpdate.put("analysisType", analysis.getAnalysisType());
        finalUpdate.put("status", finalStatus);
        finalUpdate.put("result", resultText);
        sessionManager.sendTextMessage(sessionId, finalUpdate);
    }
}
