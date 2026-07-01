package com.example.prreview.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateReviewTaskRequest(
        @NotBlank(message = "PR URL cannot be empty")
        String prUrl,
        String githubToken
) {
}
