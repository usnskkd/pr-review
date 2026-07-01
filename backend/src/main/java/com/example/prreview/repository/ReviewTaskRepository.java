package com.example.prreview.repository;

import com.example.prreview.entity.ReviewTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewTaskRepository extends JpaRepository<ReviewTask, Long> {

    List<ReviewTask> findTop20ByOrderByCreatedAtDesc();
}
