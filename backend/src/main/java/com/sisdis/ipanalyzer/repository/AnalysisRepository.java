package com.sisdis.ipanalyzer.repository;

import com.sisdis.ipanalyzer.model.Analysis;
import com.sisdis.ipanalyzer.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AnalysisRepository extends JpaRepository<Analysis, Long> {
    List<Analysis> findByUserOrderByCreatedAtDesc(User user);
    List<Analysis> findAllByOrderByCreatedAtDesc();
}
