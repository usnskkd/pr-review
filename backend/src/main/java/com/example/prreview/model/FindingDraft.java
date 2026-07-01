package com.example.prreview.model;

import com.example.prreview.enums.Confidence;
import com.example.prreview.enums.Severity;

public record FindingDraft(
        String filePath,
        Integer lineNumber,
        Severity severity,
        Confidence confidence,
        String category,
        String title,
        String description,
        String suggestion
) {
}
