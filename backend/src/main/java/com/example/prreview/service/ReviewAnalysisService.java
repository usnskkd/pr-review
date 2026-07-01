package com.example.prreview.service;

import com.example.prreview.client.GithubClient;
import com.example.prreview.entity.ChangedFile;
import com.example.prreview.entity.ReviewFinding;
import com.example.prreview.entity.ReviewTask;
import com.example.prreview.enums.FindingStatus;
import com.example.prreview.enums.ReviewStatus;
import com.example.prreview.enums.RiskLevel;
import com.example.prreview.enums.Severity;
import com.example.prreview.model.AiReviewResult;
import com.example.prreview.model.FindingDraft;
import com.example.prreview.model.GithubChangedFile;
import com.example.prreview.model.GithubPrCoordinate;
import com.example.prreview.model.GithubPullRequest;
import com.example.prreview.model.PullRequestContext;
import com.example.prreview.repository.ChangedFileRepository;
import com.example.prreview.repository.ReviewFindingRepository;
import com.example.prreview.repository.ReviewTaskRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Service
public class ReviewAnalysisService {

    private final ReviewTaskRepository taskRepository;
    private final ChangedFileRepository changedFileRepository;
    private final ReviewFindingRepository findingRepository;
    private final GithubClient githubClient;
    private final AiReviewService aiReviewService;

    public ReviewAnalysisService(ReviewTaskRepository taskRepository,
                                 ChangedFileRepository changedFileRepository,
                                 ReviewFindingRepository findingRepository,
                                 GithubClient githubClient,
                                 AiReviewService aiReviewService) {
        this.taskRepository = taskRepository;
        this.changedFileRepository = changedFileRepository;
        this.findingRepository = findingRepository;
        this.githubClient = githubClient;
        this.aiReviewService = aiReviewService;
    }

    @Async("reviewTaskExecutor")
    public CompletableFuture<Void> analyzeAsync(Long taskId, GithubPrCoordinate coordinate, String githubToken) {
        Optional<ReviewTask> optionalTask = taskRepository.findById(taskId);
        if (optionalTask.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        ReviewTask task = optionalTask.get();
        try {
            markRunning(task);

            GithubPullRequest pullRequest = githubClient.fetchPullRequest(coordinate, githubToken);
            updateTaskWithGithubMetadata(task, pullRequest);

            changedFileRepository.deleteByTaskId(task.getId());
            findingRepository.deleteByTaskId(task.getId());

            List<ChangedFile> files = githubClient.fetchChangedFiles(coordinate, githubToken).stream()
                    .map(file -> toEntity(task.getId(), file))
                    .toList();
            files = changedFileRepository.saveAll(files);

            AiReviewResult reviewResult = aiReviewService.analyze(new PullRequestContext(task, files));
            saveFindings(task.getId(), files, reviewResult.findings());
            applyFileRiskLevels(files, reviewResult.findings());

            task.setSummary(reviewResult.summary());
            task.setRiskLevel(reviewResult.riskLevel());
            task.setStatus(ReviewStatus.COMPLETED);
            taskRepository.save(task);
        } catch (Exception ex) {
            task.setStatus(ReviewStatus.FAILED);
            task.setErrorMessage(ex.getMessage());
            taskRepository.save(task);
        }
        return CompletableFuture.completedFuture(null);
    }

    private void markRunning(ReviewTask task) {
        task.setStatus(ReviewStatus.RUNNING);
        task.setErrorMessage(null);
        taskRepository.save(task);
    }

    private void updateTaskWithGithubMetadata(ReviewTask task, GithubPullRequest pullRequest) {
        task.setTitle(pullRequest.title());
        task.setAuthor(pullRequest.author());
        task.setBaseBranch(pullRequest.baseBranch());
        task.setHeadBranch(pullRequest.headBranch());
        task.setBaseSha(pullRequest.baseSha());
        task.setHeadSha(pullRequest.headSha());
        task.setChangedFileCount(pullRequest.changedFiles());
        task.setAdditions(pullRequest.additions());
        task.setDeletions(pullRequest.deletions());
        taskRepository.save(task);
    }

    private ChangedFile toEntity(Long taskId, GithubChangedFile source) {
        ChangedFile file = new ChangedFile();
        file.setTaskId(taskId);
        file.setFilePath(source.filePath());
        file.setStatus(source.status());
        file.setAdditions(source.additions());
        file.setDeletions(source.deletions());
        file.setChanges(source.changes());
        file.setPatch(source.patch());
        file.setRiskLevel(RiskLevel.LOW);
        return file;
    }

    private void saveFindings(Long taskId, List<ChangedFile> files, List<FindingDraft> findingDrafts) {
        Map<String, ChangedFile> fileByPath = new HashMap<>();
        for (ChangedFile file : files) {
            fileByPath.put(file.getFilePath(), file);
        }

        List<ReviewFinding> findings = findingDrafts.stream().map(draft -> {
            ChangedFile file = fileByPath.get(draft.filePath());
            ReviewFinding finding = new ReviewFinding();
            finding.setTaskId(taskId);
            finding.setFileId(file == null ? null : file.getId());
            finding.setFilePath(draft.filePath());
            finding.setLineNumber(draft.lineNumber());
            finding.setSeverity(draft.severity());
            finding.setConfidence(draft.confidence());
            finding.setCategory(draft.category());
            finding.setTitle(draft.title());
            finding.setDescription(draft.description());
            finding.setSuggestion(draft.suggestion());
            finding.setStatus(FindingStatus.PENDING);
            return finding;
        }).toList();
        findingRepository.saveAll(findings);
    }

    private void applyFileRiskLevels(List<ChangedFile> files, List<FindingDraft> findings) {
        Map<String, RiskLevel> riskByFile = new HashMap<>();
        for (FindingDraft finding : findings) {
            if (finding.filePath() == null || finding.filePath().isBlank()) {
                continue;
            }
            RiskLevel risk = finding.severity() == Severity.P0 || finding.severity() == Severity.P1
                    ? RiskLevel.HIGH
                    : finding.severity() == Severity.P2 ? RiskLevel.MEDIUM : RiskLevel.LOW;
            riskByFile.merge(finding.filePath(), risk, this::max);
        }

        for (ChangedFile file : files) {
            file.setRiskLevel(riskByFile.getOrDefault(file.getFilePath(), RiskLevel.LOW));
        }
        changedFileRepository.saveAll(files);
    }

    private RiskLevel max(RiskLevel left, RiskLevel right) {
        return left.ordinal() >= right.ordinal() ? left : right;
    }
}
