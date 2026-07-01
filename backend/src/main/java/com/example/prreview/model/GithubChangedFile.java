package com.example.prreview.model;

public record GithubChangedFile(
        String filePath,
        String status,
        int additions,
        int deletions,
        int changes,
        String patch
) {
}
