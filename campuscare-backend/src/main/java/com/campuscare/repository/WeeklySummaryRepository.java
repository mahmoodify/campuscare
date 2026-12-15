package com.campuscare.repository;

import com.campuscare.domain.WeeklySummary;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeeklySummaryRepository extends JpaRepository<WeeklySummary, Long> {
    List<WeeklySummary> findAllByOrderByGeneratedAtDescIdDesc();
}
