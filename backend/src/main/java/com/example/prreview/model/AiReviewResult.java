package com.example.prreview.model;

import com.example.prreview.enums.RiskLevel;

import java.util.List;

public record AiReviewResult(
        String summary,
        RiskLevel riskLevel,
        List<FindingDraft> findings
) {
}
