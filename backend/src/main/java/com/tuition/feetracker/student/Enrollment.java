package com.tuition.feetracker.student;

import java.time.LocalDate;

import com.tuition.feetracker.batch.Batch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Links one student to one batch (the student attends that batch). */
@Entity
@Table(name = "enrollments")
public class Enrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id")
    private Batch batch;

    @Column(name = "joined_on", nullable = false)
    private LocalDate joinedOn;

    protected Enrollment() {
        // required by JPA
    }

    public Enrollment(Student student, Batch batch) {
        this.student = student;
        this.batch = batch;
        this.joinedOn = LocalDate.now();
    }

    public Long getId() { return id; }
    public Student getStudent() { return student; }
    public Batch getBatch() { return batch; }
    public LocalDate getJoinedOn() { return joinedOn; }
}
