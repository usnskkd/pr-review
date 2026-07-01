package com.example.prreview.controller;

import com.example.prreview.dto.CreateReviewTaskRequest;
import com.example.prreview.dto.ReviewTaskDetailResponse;
import com.example.prreview.dto.ReviewTaskResponse;
import com.example.prreview.service.ReviewTaskService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/review-tasks")
public class ReviewTaskController {

    private final ReviewTaskService reviewTaskService;

    public ReviewTaskController(ReviewTaskService reviewTaskService) {
        this.reviewTaskService = reviewTaskService;
    }

    @PostMapping
    public ReviewTaskResponse create(@Valid @RequestBody CreateReviewTaskRequest request) {
        return reviewTaskService.create(request);
    }

    @GetMapping("/{taskId}")
    public ReviewTaskDetailResponse getDetail(@PathVariable Long taskId) {
        return reviewTaskService.getDetail(taskId);
    }

    @GetMapping
    public List<ReviewTaskResponse> listRecent() {
        return reviewTaskService.listRecent();
    }
}
