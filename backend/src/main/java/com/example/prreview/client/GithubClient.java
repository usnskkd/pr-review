package com.example.prreview.client;

import com.example.prreview.model.GithubChangedFile;
import com.example.prreview.model.GithubPrCoordinate;
import com.example.prreview.model.GithubPullRequest;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;

@Component
public class GithubClient {

    private final RestClient restClient;

    public GithubClient(RestClient.Builder builder) {
        this.restClient = builder.baseUrl("https://api.github.com").build();
    }

    public GithubPullRequest fetchPullRequest(GithubPrCoordinate coordinate, String githubToken) {
        try {
            JsonNode node = withGithubHeaders(
                    restClient.get()
                            .uri("/repos/{owner}/{repo}/pulls/{number}",
                                    coordinate.owner(), coordinate.repo(), coordinate.prNumber()),
                    githubToken
            ).retrieve().body(JsonNode.class);

            if (node == null) {
                throw new IllegalStateException("GitHub returned an empty PR response.");
            }

            return new GithubPullRequest(
                    node.path("title").asText(""),
                    node.path("user").path("login").asText(""),
                    node.path("base").path("ref").asText(""),
                    node.path("head").path("ref").asText(""),
                    node.path("base").path("sha").asText(""),
                    node.path("head").path("sha").asText(""),
                    node.path("changed_files").asInt(0),
                    node.path("additions").asInt(0),
                    node.path("deletions").asInt(0)
            );
        } catch (RestClientResponseException ex) {
            throw new IllegalStateException("Failed to fetch PR metadata from GitHub: " + ex.getStatusCode() + " " + ex.getResponseBodyAsString(), ex);
        }
    }

    public List<GithubChangedFile> fetchChangedFiles(GithubPrCoordinate coordinate, String githubToken) {
        List<GithubChangedFile> files = new ArrayList<>();
        int page = 1;

        while (true) {
            try {
                int currentPage = page;
                JsonNode node = withGithubHeaders(
                        restClient.get()
                                .uri(uriBuilder -> uriBuilder
                                        .path("/repos/{owner}/{repo}/pulls/{number}/files")
                                        .queryParam("per_page", 100)
                                        .queryParam("page", currentPage)
                                        .build(coordinate.owner(), coordinate.repo(), coordinate.prNumber())),
                        githubToken
                ).retrieve().body(JsonNode.class);

                if (node == null || !node.isArray() || node.isEmpty()) {
                    break;
                }

                for (JsonNode item : node) {
                    files.add(new GithubChangedFile(
                            item.path("filename").asText(""),
                            item.path("status").asText(""),
                            item.path("additions").asInt(0),
                            item.path("deletions").asInt(0),
                            item.path("changes").asInt(0),
                            item.path("patch").asText("")
                    ));
                }

                if (node.size() < 100) {
                    break;
                }
                page++;
            } catch (RestClientResponseException ex) {
                throw new IllegalStateException("Failed to fetch PR changed files from GitHub: " + ex.getStatusCode() + " " + ex.getResponseBodyAsString(), ex);
            }
        }

        return files;
    }

    private RestClient.RequestHeadersSpec<?> withGithubHeaders(RestClient.RequestHeadersSpec<?> spec, String githubToken) {
        RestClient.RequestHeadersSpec<?> request = spec
                .accept(MediaType.APPLICATION_JSON)
                .header("X-GitHub-Api-Version", "2022-11-28");
        if (githubToken != null && !githubToken.isBlank()) {
            request = request.header(HttpHeaders.AUTHORIZATION, "Bearer " + githubToken.trim());
        }
        return request;
    }
}
