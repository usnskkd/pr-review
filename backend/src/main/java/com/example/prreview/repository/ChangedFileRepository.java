package com.example.prreview.repository;

import com.example.prreview.entity.ChangedFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChangedFileRepository extends JpaRepository<ChangedFile, Long> {

    List<ChangedFile> findByTaskIdOrderByIdAsc(Long taskId);

    void deleteByTaskId(Long taskId);
}
