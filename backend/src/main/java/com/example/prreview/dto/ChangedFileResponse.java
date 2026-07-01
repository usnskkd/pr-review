package com.example.prreview.dto;

import com.example.prreview.entity.ChangedFile;
import com.example.prreview.enums.RiskLevel;

public record ChangedFileResponse(
        Long id,
        String filePath,
        String status,
        Integer additions,
        Integer deletions,
        Integer changes,
        String patch,
        RiskLevel riskLevel
) {
    public static ChangedFileResponse from(ChangedFile file) {
        return new ChangedFileResponse(
                file.getId(),
                file.getFilePath(),
                file.getStatus(),
                file.getAdditions(),
                file.getDeletions(),
                file.getChanges(),
                file.getPatch(),
                file.getRiskLevel()
        );
    }
}
