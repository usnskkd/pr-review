package com.example.prreview.service;

import com.example.prreview.dto.ChangedFileResponse;
import com.example.prreview.dto.CreateReviewTaskRequest;
import com.example.prreview.dto.ReviewFindingResponse;
import com.example.prreview.dto.ReviewTaskDetailResponse;
import com.example.prreview.dto.ReviewTaskResponse;
import com.example.prreview.entity.ReviewTask;
import com.example.prreview.enums.ReviewStatus;
import com.example.prreview.model.GithubPrCoordinate;
import com.example.prreview.repository.ChangedFileRepository;
import com.example.prreview.repository.ReviewFindingRepository;
import com.example.prreview.repository.ReviewTaskRepository;
import com.example.prreview.util.GithubPrUrlParser;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReviewTaskService {

    private final ReviewTaskRepository taskRepository;
    private final ChangedFileRepository changedFileRepository;
    private final ReviewFindingRepository findingRepository;
    private final ReviewAnalysisService reviewAnalysisService;

    public ReviewTaskService(ReviewTaskRepository taskRepository,
                             ChangedFileRepository changedFileRepository,
                             ReviewFindingRepository findingRepository,
                             ReviewAnalysisService reviewAnalysisService) {
        this.taskRepository = taskRepository;
        this.changedFileRepository = changedFileRepository;
        this.findingRepository = findingRepository;
        this.reviewAnalysisService = reviewAnalysisService;
    }

    public ReviewTaskResponse create(CreateReviewTaskRequest request) {
        GithubPrCoordinate coordinate = GithubPrUrlParser.parse(request.prUrl());

        ReviewTask task = new ReviewTask();
        task.setPrUrl(request.prUrl().trim());
        task.setRepoOwner(coordinate.owner());
        task.setRepoName(coordinate.repo());
        task.setPrNumber(coordinate.prNumber());
        task.setStatus(ReviewStatus.PENDING);
        task = taskRepository.save(task);

        reviewAnalysisService.analyzeAsync(task.getId(), coordinate, request.githubToken());
        return ReviewTaskResponse.from(task);
    }

    public ReviewTaskDetailResponse getDetail(Long taskId) {
        ReviewTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Review task not found."));
        return new ReviewTaskDetailResponse(
                ReviewTaskResponse.from(task),
                changedFileRepository.findByTaskIdOrderByIdAsc(taskId).stream()
                        .map(ChangedFileResponse::from)
                        .toList(),
                findingRepository.findByTaskIdOrderBySeverityAscIdAsc(taskId).stream()
                        .map(ReviewFindingResponse::from)
                        .toList()
        );
    }

    public List<ReviewTaskResponse> listRecent() {
        return taskRepository.findTop20ByOrderByCreatedAtDesc().stream()
                .map(ReviewTaskResponse::from)
                .toList();
    }
}
