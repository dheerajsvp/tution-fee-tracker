package com.tuition.feetracker;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class FeeTrackerApplication {

    public static void main(String[] args) {
        // Fix the zone before anything starts. Some JDKs report the legacy name "Asia/Calcutta",
        // which newer PostgreSQL servers reject. It also makes "today" (used for overdue) the centre's local date.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        SpringApplication.run(FeeTrackerApplication.class, args);
    }
}
