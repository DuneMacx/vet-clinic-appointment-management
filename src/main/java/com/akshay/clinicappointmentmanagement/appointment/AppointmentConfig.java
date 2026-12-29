package com.akshay.clinicappointmentmanagement.appointment;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Part of clinic-appointment-management, an open source project by Akshay.
 *
 * @author Akshay
 */
@Configuration
@EnableScheduling
class AppointmentConfig {
    @Bean
    Clock clinicClock(@Value("${clinic.zone:Asia/Kolkata}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
