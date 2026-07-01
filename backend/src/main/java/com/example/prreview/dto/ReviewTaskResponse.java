package com.example.prreview.dto;

import com.example.prreview.entity.ReviewTask;
import com.example.prreview.enums.ReviewStatus;
import com.example.prreview.enums.RiskLevel;

import java.time.LocalDateTime;

public record ReviewTaskResponse(
        Long id,
        String prUrl,
        String repoOwner,
        String repoName,
        Integer prNumber,
        String title,
        String author,
        ReviewStatus status,
        String summary,
        RiskLevel riskLevel,
        String errorMessage,
        Integer changedFileCount,
        Integer additions,
        Integer deletions,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ReviewTaskResponse from(ReviewTask task) {
        return new ReviewTaskResponse(
                task.getId(),
                task.getPrUrl(),
                task.getRepoOwner(),
                task.getRepoName(),
                task.getPrNumber(),
                task.getTitle(),
                task.getAuthor(),
                task.getStatus(),
                task.getSummary(),
                task.getRiskLevel(),
                task.getErrorMessage(),
                task.getChangedFileCount(),
                task.getAdditions(),
                task.getDeletions(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
