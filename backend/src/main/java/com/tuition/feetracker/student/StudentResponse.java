package com.tuition.feetracker.student;

import java.util.List;

public record StudentResponse(Long id, String name, String parentName, String parentPhone, String parentEmail,
                              boolean active, List<BatchSummary> batches) {

    /** The few batch fields worth showing next to a student. "active" lets the UI mark batches that are closed. */
    public record BatchSummary(Long id, String name, String subject, boolean active) {
    }

    public static StudentResponse from(Student student, List<Enrollment> enrollments) {
        List<BatchSummary> batches = enrollments.stream()
                .map(e -> new BatchSummary(e.getBatch().getId(), e.getBatch().getName(), e.getBatch().getSubject(),
                        e.getBatch().isActive()))
                .toList();
        return new StudentResponse(student.getId(), student.getName(), student.getParentName(),
                student.getParentPhone(), student.getParentEmail(), student.isActive(), batches);
    }
}
