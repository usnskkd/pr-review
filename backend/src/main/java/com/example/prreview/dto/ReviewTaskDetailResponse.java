package com.example.prreview.dto;

import java.util.List;

public record ReviewTaskDetailResponse(
        ReviewTaskResponse task,
        List<ChangedFileResponse> files,
        List<ReviewFindingResponse> findings
) {
}
