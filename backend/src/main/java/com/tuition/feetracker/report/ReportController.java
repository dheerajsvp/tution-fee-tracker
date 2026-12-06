package com.tuition.feetracker.report;

import java.time.YearMonth;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tuition.feetracker.common.PageResponse;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api")
@Validated
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /** GET /api/reports/pending?month=2026-11&batchId=1&studentId=3&page=0&size=20 (all filters optional) */
    @GetMapping("/reports/pending")
    public PageResponse<DueRow> pendingDues(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) Long batchId,
            @RequestParam(required = false) Long studentId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return reportService.pendingDues(month, batchId, studentId, page, size);
    }

    /** GET /api/dues/months: the months that have dues, newest first, for example ["2026-11","2026-10"]. */
    @GetMapping("/dues/months")
    public List<YearMonth> monthsWithDues() {
        return reportService.monthsWithDues();
    }

    /** GET /api/dues/5: one due with its current outstanding balance. */
    @GetMapping("/dues/{id}")
    public DueRow dueDetails(@PathVariable Long id) {
        return reportService.dueDetails(id);
    }

    /** GET /api/dashboard?month=2026-12 */
    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return reportService.dashboard(month);
    }

    /** GET /api/dashboard/batches?month=2026-12: the same totals split by batch, most pending first. */
    @GetMapping("/dashboard/batches")
    public List<BatchDashboardRow> dashboardByBatch(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return reportService.dashboardByBatch(month);
    }
}
