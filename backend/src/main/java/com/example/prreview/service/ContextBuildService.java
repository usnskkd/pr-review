package com.example.prreview.service;

import com.example.prreview.config.AppProperties;
import com.example.prreview.entity.ChangedFile;
import com.example.prreview.model.PullRequestContext;
import org.springframework.stereotype.Service;

@Service
public class ContextBuildService {

    private final AppProperties appProperties;

    public ContextBuildService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String buildPromptContext(PullRequestContext context) {
        StringBuilder builder = new StringBuilder();
        builder.append("PR URL: ").append(context.task().getPrUrl()).append('\n');
        builder.append("Repository: ")
                .append(context.task().getRepoOwner()).append('/')
                .append(context.task().getRepoName()).append('\n');
        builder.append("PR Number: ").append(context.task().getPrNumber()).append('\n');
        builder.append("Title: ").append(nullToEmpty(context.task().getTitle())).append('\n');
        builder.append("Author: ").append(nullToEmpty(context.task().getAuthor())).append('\n');
        builder.append("Base Branch: ").append(nullToEmpty(context.task().getBaseBranch())).append('\n');
        builder.append("Head Branch: ").append(nullToEmpty(context.task().getHeadBranch())).append('\n');
        builder.append("Changed Files: ").append(context.files().size()).append('\n');
        builder.append('\n');

        builder.append("Changed file overview:\n");
        for (ChangedFile file : context.files()) {
            builder.append("- ")
                    .append(file.getFilePath())
                    .append(" [").append(file.getStatus()).append("]")
                    .append(" +").append(value(file.getAdditions()))
                    .append(" -").append(value(file.getDeletions()))
                    .append('\n');
        }

        builder.append("\nUnified diffs:\n");
        for (ChangedFile file : context.files()) {
            builder.append("\n--- FILE: ").append(file.getFilePath()).append('\n');
            builder.append("status=").append(file.getStatus())
                    .append(", additions=").append(value(file.getAdditions()))
                    .append(", deletions=").append(value(file.getDeletions()))
                    .append('\n');
            builder.append(truncatePatch(file.getPatch(), 9000)).append('\n');
        }

        int maxChars = appProperties.getAi().getMaxContextChars();
        if (builder.length() > maxChars) {
            return builder.substring(0, maxChars) + "\n\n[TRUNCATED: PR context exceeded " + maxChars + " characters.]";
        }
        return builder.toString();
    }

    private String truncatePatch(String patch, int maxChars) {
        if (patch == null || patch.isBlank()) {
            return "[No patch available. This may be a binary file or a very large diff.]";
        }
        if (patch.length() <= maxChars) {
            return patch;
        }
        return patch.substring(0, maxChars) + "\n[TRUNCATED FILE PATCH]";
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
