package com.sisdis.ipanalyzer.repository;

import com.sisdis.ipanalyzer.model.PlanPagos;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface PlanPagosRepository extends JpaRepository<PlanPagos, Long> {
    Optional<PlanPagos> findByName(String name);
    boolean existsByName(String name);
}
