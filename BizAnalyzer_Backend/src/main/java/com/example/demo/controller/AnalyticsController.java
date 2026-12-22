package com.example.demo.controller;

import com.example.demo.analytics.AnalyticsResponse;
import com.example.demo.analytics.AnalyticsService;
import com.example.demo.config.BusinessTime;
import com.example.demo.exception.BusinessException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping
    public AnalyticsResponse get(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(defaultValue = "false") boolean fresh) {
        int selectedYear = year == null ? BusinessTime.today().getYear() : year;
        if (selectedYear < 2000 || selectedYear > 2100 || (month != null && (month < 1 || month > 12))) {
            throw new BusinessException("Choose a valid year and month.");
        }
        if (fresh) analytics.clearCache();
        return analytics.get(selectedYear, month);
    }
}
