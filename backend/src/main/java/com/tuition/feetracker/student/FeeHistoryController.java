package com.tuition.feetracker.student;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/students")
public class FeeHistoryController {

    private final FeeHistoryService feeHistoryService;

    public FeeHistoryController(FeeHistoryService feeHistoryService) {
        this.feeHistoryService = feeHistoryService;
    }

    /** GET /api/students/5/fee-history */
    @GetMapping("/{id}/fee-history")
    public FeeHistoryResponse feeHistory(@PathVariable Long id) {
        return feeHistoryService.feeHistory(id);
    }
}
