package com.tuition.feetracker.due;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.tuition.feetracker.batch.Batch;
import com.tuition.feetracker.student.Student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One fee owed: one student, one batch, one month.
 * The database guarantees there is never more than one per (student, batch, month).
 */
@Entity
@Table(name = "dues")
public class Due {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id")
    private Batch batch;

    /** Always the 1st of the month. */
    @Column(nullable = false)
    private LocalDate month;

    /** The batch fee at the time the due was generated (a snapshot, not a link to the current fee). */
    @Column(nullable = false)
    private BigDecimal amount;

    protected Due() {
        // required by JPA
    }

    public Due(Student student, Batch batch, LocalDate month, BigDecimal amount) {
        this.student = student;
        this.batch = batch;
        this.month = month;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public Student getStudent() { return student; }
    public Batch getBatch() { return batch; }
    public LocalDate getMonth() { return month; }
    public BigDecimal getAmount() { return amount; }
}
