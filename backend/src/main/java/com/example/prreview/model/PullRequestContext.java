package com.example.prreview.model;

import com.example.prreview.entity.ChangedFile;
import com.example.prreview.entity.ReviewTask;

import java.util.List;

public record PullRequestContext(
        ReviewTask task,
        List<ChangedFile> files
) {
}
