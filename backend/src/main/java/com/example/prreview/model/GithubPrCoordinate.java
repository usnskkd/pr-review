package com.example.prreview.model;

public record GithubPrCoordinate(
        String owner,
        String repo,
        int prNumber
) {
}
