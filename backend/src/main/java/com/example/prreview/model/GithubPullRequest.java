package com.example.prreview.model;

public record GithubPullRequest(
        String title,
        String author,
        String baseBranch,
        String headBranch,
        String baseSha,
        String headSha,
        int changedFiles,
        int additions,
        int deletions
) {
}
