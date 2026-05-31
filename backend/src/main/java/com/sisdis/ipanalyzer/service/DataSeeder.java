package com.sisdis.ipanalyzer.service;

import com.sisdis.ipanalyzer.model.PlanPagos;
import com.sisdis.ipanalyzer.model.Role;
import com.sisdis.ipanalyzer.model.User;
import com.sisdis.ipanalyzer.repository.PlanPagosRepository;
import com.sisdis.ipanalyzer.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements CommandLineRunner {

    private final PlanPagosRepository planRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(PlanPagosRepository planRepository, UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.planRepository = planRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Seed Default Plans if not present
        PlanPagos freePlan = seedPlan("Plan Básico (Gratuito)", 0.0,
                "Análisis básico de IPs de forma limitada. Hasta 100 análisis al mes.", 100);
        PlanPagos premiumPlan = seedPlan("Plan Premium (Profesional)", 19.99,
                "Análisis ilimitado de IPs, acceso a geolocalización avanzada, ASN y comandos de red.", 1000);
        PlanPagos enterprisePlan = seedPlan("Plan Enterprise (Corporativo)", 99.99,
                "Todos los análisis ilimitados, mayor velocidad de procesamiento y soporte dedicado.", 99999);

        // Seed Default Admin if not present
        if (!userRepository.existsByUsername("admin")) {
            User admin = User.builder()
                    .username("admin")
                    .password(passwordEncoder.encode("admin123"))
                    .email("admin@ipanalyzer.com")
                    .role(Role.ROLE_ADMIN)
                    .plan(enterprisePlan)
                    .enabled(true)
                    .build();
            userRepository.save(admin);
            System.out.println("[DataSeeder] Seeded default admin account (admin/admin123).");
        }

        // Seed Default User if not present
        if (!userRepository.existsByUsername("user")) {
            User user = User.builder()
                    .username("user")
                    .password(passwordEncoder.encode("user123"))
                    .email("user@ipanalyzer.com")
                    .role(Role.ROLE_USER)
                    .plan(freePlan)
                    .enabled(true)
                    .build();
            userRepository.save(user);
            System.out.println("[DataSeeder] Seeded default user account (user/user123) with Free Plan.");
        }
    }

    private PlanPagos seedPlan(String name, double price, String desc, int limit) {
        return planRepository.findByName(name).orElseGet(() -> {
            PlanPagos plan = PlanPagos.builder()
                    .name(name)
                    .price(price)
                    .description(desc)
                    .maxAnalysesPerMonth(limit)
                    .build();
            PlanPagos saved = planRepository.save(plan);
            System.out.println("[DataSeeder] Seeded plan: " + name);
            return saved;
        });
    }
}
