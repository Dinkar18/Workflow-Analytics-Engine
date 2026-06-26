package com.wae.analytics.controller;

import com.wae.analytics.dto.DashboardResponse;
import com.wae.analytics.service.AnalyticsService;
import com.wae.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class DashboardController {

    private final AnalyticsService analyticsService;

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DashboardResponse> getDashboard() {
        return ApiResponse.success(analyticsService.getDashboard());
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DashboardResponse> getMetrics() {
        return ApiResponse.success(analyticsService.getDashboard());
    }
}
