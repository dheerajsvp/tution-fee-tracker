package com.tuition.feetracker;

import java.util.TimeZone;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Sets the JVM time zone to Asia/Kolkata before anything else (including the database connection).
 *
 * Why: some JDKs report the legacy zone name "Asia/Calcutta", and newer PostgreSQL servers reject it
 * when the JDBC driver sends it at connect time, so the app (and the tests) could not start.
 * It also makes "today" (used for the overdue check) the centre's local date.
 *
 * It is registered in META-INF/spring.factories, so Spring runs it for the real app and for tests alike.
 * (A static block or main() would not work: tests never call main(), and Spring does not initialise the
 * application class while loading a test.)
 */
public class TimeZoneInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }
}
