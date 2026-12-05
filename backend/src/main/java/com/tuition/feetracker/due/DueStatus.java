package com.tuition.feetracker.due;

/** Derived from how much has been paid. It is never stored. */
public enum DueStatus {
    PENDING,   // nothing paid
    PARTIAL,   // some paid, some still owed
    PAID       // fully paid
}
