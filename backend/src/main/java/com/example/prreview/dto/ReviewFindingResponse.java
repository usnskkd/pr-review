package com.example.prreview.dto;

import com.example.prreview.entity.ReviewFinding;
import com.example.prreview.enums.Confidence;
import com.example.prreview.enums.FindingStatus;
import com.example.prreview.enums.Severity;

public record ReviewFindingResponse(
        Long id,
        Long fileId,
        String filePath,
        Integer lineNumber,
        Severity severity,
        Confidence confidence,
        String category,
        String title,
        String description,
        String suggestion,
        FindingStatus status
) {
    public static ReviewFindingResponse from(ReviewFinding finding) {
        return new ReviewFindingResponse(
                finding.getId(),
                finding.getFileId(),
                finding.getFilePath(),
                finding.getLineNumber(),
                finding.getSeverity(),
                finding.getConfidence(),
                finding.getCategory(),
                finding.getTitle(),
                finding.getDescription(),
                finding.getSuggestion(),
                finding.getStatus()
        );
    }
}
