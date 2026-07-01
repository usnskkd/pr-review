package com.example.prreview.util;

import com.example.prreview.model.GithubPrCoordinate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GithubPrUrlParserTest {

    @Test
    void parseFullGithubPrUrl() {
        GithubPrCoordinate coordinate = GithubPrUrlParser.parse("https://github.com/octocat/Hello-World/pull/1");

        assertThat(coordinate.owner()).isEqualTo("octocat");
        assertThat(coordinate.repo()).isEqualTo("Hello-World");
        assertThat(coordinate.prNumber()).isEqualTo(1);
    }

    @Test
    void parseGithubPrUrlWithoutScheme() {
        GithubPrCoordinate coordinate = GithubPrUrlParser.parse("github.com/octocat/Hello-World/pull/1");

        assertThat(coordinate.owner()).isEqualTo("octocat");
        assertThat(coordinate.repo()).isEqualTo("Hello-World");
        assertThat(coordinate.prNumber()).isEqualTo(1);
    }

    @Test
    void rejectNonPrUrl() {
        assertThatThrownBy(() -> GithubPrUrlParser.parse("https://github.com/octocat/Hello-World"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("GitHub PR link");
    }
}
