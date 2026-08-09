package com.medical.controller;

import com.medical.common.annotation.RequireRole;
import com.medical.common.result.R;
import com.medical.analytics.ClickHouseAnalyticsService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Stage 4 historical analytics APIs backed by ClickHouse when enabled. */
@RestController
@RequestMapping("/api/analytics")
@RequireRole({1, 2, 3})
public class AnalyticsController {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final ObjectProvider<ClickHouseAnalyticsService> analyticsServiceProvider;

    public AnalyticsController(ObjectProvider<ClickHouseAnalyticsService> analyticsServiceProvider) {
        this.analyticsServiceProvider = analyticsServiceProvider;
    }

    @GetMapping("/status")
    public R<?> status() { return R.ok(service().status()); }

    @GetMapping("/vitals/trend")
    public R<?> vitalTrend(@RequestParam Long elderId, @RequestParam Integer dataType,
                            @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return R.ok(service().vitalTrend(elderId, dataType, parse(from, LocalDateTime.now().minusDays(7)), parse(to, LocalDateTime.now())));
    }

    @GetMapping("/warnings/summary")
    public R<?> warningSummary(@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return R.ok(service().warningSummary(parse(from, LocalDateTime.now().minusDays(7)), parse(to, LocalDateTime.now())));
    }

    @GetMapping("/elder/{elderId}/profile")
    public R<?> elderProfile(@PathVariable Long elderId) { return R.ok(service().elderProfile(elderId)); }

    @GetMapping("/overview")
    public R<?> overview() { return R.ok(service().overview()); }

    private ClickHouseAnalyticsService service() {
        ClickHouseAnalyticsService service = analyticsServiceProvider.getIfAvailable();
        if (service == null) throw new IllegalStateException("ClickHouse analytics is disabled. Set ANALYTICS_CLICKHOUSE_ENABLED=true.");
        return service;
    }
    private LocalDateTime parse(String value, LocalDateTime fallback) { return value == null || value.isBlank() ? fallback : LocalDateTime.parse(value, TIME); }
}
