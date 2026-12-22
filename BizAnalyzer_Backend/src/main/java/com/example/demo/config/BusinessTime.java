package com.example.demo.config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** The shop runs on Indian time, while the server clock is UTC. */
public final class BusinessTime {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private BusinessTime() {}

    public static LocalDateTime now() { return LocalDateTime.now(ZONE); }

    public static LocalDate today() { return LocalDate.now(ZONE); }
}
