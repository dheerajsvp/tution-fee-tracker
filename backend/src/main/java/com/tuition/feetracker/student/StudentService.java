package com.tuition.feetracker.student;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tuition.feetracker.batch.Batch;
import com.tuition.feetracker.batch.BatchRepository;
import com.tuition.feetracker.common.ConflictException;
import com.tuition.feetracker.common.PageResponse;
import com.tuition.feetracker.common.ResourceNotFoundException;

@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final BatchRepository batchRepository;
    private final EnrollmentRepository enrollmentRepository;

    public StudentService(StudentRepository studentRepository, BatchRepository batchRepository,
                          EnrollmentRepository enrollmentRepository) {
        this.studentRepository = studentRepository;
        this.batchRepository = batchRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    @Transactional
    public StudentResponse create(StudentRequest request) {
        List<Batch> batches = findBatches(request.batchIds());
        batches.forEach(this::requireActive);       // a new student cannot join a closed batch

        Student student = new Student();
        applyDetails(student, request);
        studentRepository.save(student);

        List<Enrollment> enrollments = new ArrayList<>();
        for (Batch batch : batches) {
            enrollments.add(enrollmentRepository.save(new Enrollment(student, batch)));
        }
        return StudentResponse.from(student, enrollments);
    }

    @Transactional(readOnly = true)
    public StudentResponse get(Long id) {
        Student student = findOrThrow(id);
        return StudentResponse.from(student, enrollmentRepository.findByStudentIdIn(List.of(id)));
    }

    /** Two queries in total: one page of students, one query for all their enrollments. */
    @Transactional(readOnly = true)
    public PageResponse<StudentResponse> list(String search, Pageable pageable) {
        Page<Student> page = studentRepository.search(search.trim(), pageable);
        List<Long> ids = page.getContent().stream().map(Student::getId).toList();

        Map<Long, List<Enrollment>> enrollmentsByStudent = ids.isEmpty() ? Map.of()
                : enrollmentRepository.findByStudentIdIn(ids).stream()
                        .collect(Collectors.groupingBy(e -> e.getStudent().getId()));

        return PageResponse.from(page,
                s -> StudentResponse.from(s, enrollmentsByStudent.getOrDefault(s.getId(), List.of())));
    }

    /**
     * Updates the details and makes the student's enrollments match request.batchIds exactly:
     * batches missing from the list are dropped, new ones are added, the rest are untouched.
     * Dues are not affected, because they point to student + batch directly.
     */
    @Transactional
    public StudentResponse update(Long id, StudentRequest request) {
        Student student = findOrThrow(id);
        List<Batch> wanted = findBatches(request.batchIds());
        Set<Long> wantedIds = wanted.stream().map(Batch::getId).collect(Collectors.toSet());

        List<Enrollment> current = enrollmentRepository.findByStudentIdIn(List.of(id));
        Set<Long> currentIds = current.stream().map(e -> e.getBatch().getId()).collect(Collectors.toSet());

        List<Enrollment> toRemove = current.stream().filter(e -> !wantedIds.contains(e.getBatch().getId())).toList();
        List<Enrollment> result = new ArrayList<>(current);
        result.removeAll(toRemove);
        enrollmentRepository.deleteAll(toRemove);

        for (Batch batch : wanted) {
            if (!currentIds.contains(batch.getId())) {
                requireActive(batch);               // only NEW enrollments need an active batch
                result.add(enrollmentRepository.save(new Enrollment(student, batch)));
            }
        }

        applyDetails(student, request);
        return StudentResponse.from(student, result);
    }

    /** "Delete" only switches the student off: their dues and payments must stay for the fee history. */
    @Transactional
    public void deactivate(Long id) {
        findOrThrow(id).setActive(false);
    }

    private void applyDetails(Student student, StudentRequest request) {
        student.setName(request.name().trim());
        student.setParentName(request.parentName().trim());
        student.setParentPhone(request.parentPhone().trim());
        student.setParentEmail(request.parentEmail() == null || request.parentEmail().isBlank()
                ? null : request.parentEmail().trim());
        if (request.active() != null) {
            student.setActive(request.active());
        }
    }

    /** Loads all requested batches, ignoring duplicate ids, and fails with 404 if any id does not exist. */
    private List<Batch> findBatches(List<Long> batchIds) {
        Set<Long> uniqueIds = new LinkedHashSet<>(batchIds);
        Map<Long, Batch> found = batchRepository.findAllById(uniqueIds).stream()
                .collect(Collectors.toMap(Batch::getId, Function.identity()));
        for (Long batchId : uniqueIds) {
            if (!found.containsKey(batchId)) {
                throw new ResourceNotFoundException("Batch not found: " + batchId);
            }
        }
        return uniqueIds.stream().map(found::get).toList();
    }

    private void requireActive(Batch batch) {
        if (!batch.isActive()) {
            throw new ConflictException("Batch '" + batch.getName() + "' is inactive, so students cannot join it");
        }
    }

    private Student findOrThrow(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + id));
    }
}
