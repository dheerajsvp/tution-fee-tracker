package com.tuition.feetracker.due;

import java.time.YearMonth;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dues")
public class DueController {

    private final DueGenerationService dueGenerationService;

    public DueController(DueGenerationService dueGenerationService) {
        this.dueGenerationService = dueGenerationService;
    }

    /** POST /api/dues/generate?month=2026-12. Answers 200 (not 201), because a repeat run creates nothing. */
    @PostMapping("/generate")
    public GenerationResult generate(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return dueGenerationService.generate(month);
    }
}
