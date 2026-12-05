package com.tuition.feetracker.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.tuition.feetracker.due.Due;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Money received against one due. A due can have several payments (partial payments). */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "due_id")
    private Due due;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "paid_on", nullable = false)
    private LocalDate paidOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMode mode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Payment() {
        // required by JPA
    }

    public Payment(Due due, BigDecimal amount, LocalDate paidOn, PaymentMode mode) {
        this.due = due;
        this.amount = amount;
        this.paidOn = paidOn;
        this.mode = mode;
    }

    public Long getId() { return id; }
    public Due getDue() { return due; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getPaidOn() { return paidOn; }
    public PaymentMode getMode() { return mode; }
    public Instant getCreatedAt() { return createdAt; }
}
