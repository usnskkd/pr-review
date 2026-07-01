package com.example.prreview.util;

import com.example.prreview.model.GithubPrCoordinate;

import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GithubPrUrlParser {

    private static final Pattern PATH_PATTERN = Pattern.compile("^/([^/]+)/([^/]+)/pull/(\\d+)/?.*$");

    private GithubPrUrlParser() {
    }

    public static GithubPrCoordinate parse(String prUrl) {
        try {
            String normalizedUrl = normalize(prUrl);
            URI uri = URI.create(normalizedUrl);
            String host = uri.getHost();
            if (host == null || (!host.equalsIgnoreCase("github.com") && !host.equalsIgnoreCase("www.github.com"))) {
                throw new IllegalArgumentException("Only GitHub PR URLs are supported. Example: https://github.com/owner/repo/pull/123");
            }
            Matcher matcher = PATH_PATTERN.matcher(uri.getPath());
            if (!matcher.matches()) {
                throw new IllegalArgumentException("URL must be a GitHub PR link, for example: https://github.com/owner/repo/pull/123");
            }
            return new GithubPrCoordinate(matcher.group(1), matcher.group(2), Integer.parseInt(matcher.group(3)));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid GitHub PR URL. Example: https://github.com/owner/repo/pull/123");
        }
    }

    private static String normalize(String prUrl) {
        if (prUrl == null || prUrl.trim().isBlank()) {
            throw new IllegalArgumentException("PR URL cannot be empty.");
        }
        String value = prUrl.trim();
        if (value.startsWith("github.com/") || value.startsWith("www.github.com/")) {
            return "https://" + value;
        }
        return value;
    }
}
