package com.sisdis.ipanalyzer.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "analyses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Analysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "ip_address", nullable = false)
    private String ipAddress;

    @Column(name = "analysis_type", nullable = false)
    private String analysisType; // "WHOIS", "GEOIP", "ASN", "PING", "TRACEROUTE"

    @Column(nullable = false)
    private String status; // "PENDING", "RUNNING", "COMPLETED", "FAILED"

    @Column(columnDefinition = "TEXT")
    private String result;

    @Column(name = "llm_status")
    private String llmStatus; // null, "PENDING", "RUNNING", "COMPLETED", "FAILED"

    @Column(name = "llm_result", columnDefinition = "TEXT")
    private String llmResult;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
