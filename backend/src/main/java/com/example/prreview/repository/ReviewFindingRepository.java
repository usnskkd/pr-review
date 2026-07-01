package com.example.prreview.repository;

import com.example.prreview.entity.ReviewFinding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewFindingRepository extends JpaRepository<ReviewFinding, Long> {

    List<ReviewFinding> findByTaskIdOrderBySeverityAscIdAsc(Long taskId);

    void deleteByTaskId(Long taskId);
}
