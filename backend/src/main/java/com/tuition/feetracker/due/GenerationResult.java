package com.tuition.feetracker.due;

/** created = new dues saved, skipped = dues that already existed (or were not needed). */
public record GenerationResult(int created, int skipped) {
}
