package com.sisdis.ipanalyzer.controller;

import com.sisdis.ipanalyzer.model.Analysis;
import com.sisdis.ipanalyzer.model.SystemSetting;
import com.sisdis.ipanalyzer.repository.AnalysisRepository;
import com.sisdis.ipanalyzer.repository.SystemSettingRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/analyses")
public class AdminAnalysisRestController {

    private final AnalysisRepository analysisRepository;
    private final SystemSettingRepository systemSettingRepository;

    public AdminAnalysisRestController(AnalysisRepository analysisRepository, 
                                      SystemSettingRepository systemSettingRepository) {
        this.analysisRepository = analysisRepository;
        this.systemSettingRepository = systemSettingRepository;
    }

    @GetMapping
    public ResponseEntity<List<Analysis>> getAllAnalyses() {
        return ResponseEntity.ok(analysisRepository.findAllByOrderByCreatedAtDesc());
    }

    @GetMapping("/gemini-key")
    public ResponseEntity<Map<String, String>> getGeminiKey() {
        String key = systemSettingRepository.findById("GEMINI_API_KEY")
                .map(SystemSetting::getSettingValue)
                .orElse("");
        Map<String, String> response = new HashMap<>();
        response.put("key", key);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/gemini-key")
    public ResponseEntity<Map<String, Object>> saveGeminiKey(@RequestBody Map<String, String> payload) {
        String key = payload.getOrDefault("key", "").trim();
        SystemSetting setting = SystemSetting.builder()
                .settingKey("GEMINI_API_KEY")
                .settingValue(key)
                .build();
        systemSettingRepository.save(setting);
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Clave de API de Gemini guardada correctamente.");
        return ResponseEntity.ok(response);
    }
}
