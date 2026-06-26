package com.wae.workflow.controller;

import com.wae.common.dto.ApiResponse;
import com.wae.workflow.dto.*;
import com.wae.workflow.service.WorkflowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/workflow")
@RequiredArgsConstructor
public class WorkflowController {

    private final WorkflowService workflowService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WorkflowResponse> create(@Valid @RequestBody WorkflowRequest request) {
        return ApiResponse.created(workflowService.create(request));
    }

    @GetMapping("/{workflowId}")
    public ApiResponse<WorkflowResponse> getById(@PathVariable String workflowId) {
        return ApiResponse.success(workflowService.getById(workflowId));
    }

    @GetMapping
    public ApiResponse<Page<WorkflowResponse>> list(Pageable pageable) {
        return ApiResponse.success(workflowService.listForCurrentUser(pageable));
    }
}
