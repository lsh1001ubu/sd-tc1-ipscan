package com.sisdis.ipanalyzer.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "system_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemSetting {

    @Id
    @Column(name = "setting_key", nullable = false)
    private String settingKey; // e.g., "GEMINI_API_KEY"

    @Column(name = "setting_value", columnDefinition = "TEXT")
    private String settingValue;
}
