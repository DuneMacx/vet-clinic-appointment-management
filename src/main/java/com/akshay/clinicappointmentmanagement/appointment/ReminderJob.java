package com.akshay.clinicappointmentmanagement.appointment;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Part of clinic-appointment-management, an open source project by Akshay.
 *
 * @author Akshay
 */
@Component
@ConditionalOnProperty(name = "clinic.reminders.enabled", havingValue = "true")
public class ReminderJob {
    private static final Logger LOG = LoggerFactory.getLogger(ReminderJob.class);
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final MailSender mail;
    private final String from;

    public ReminderJob(JdbcTemplate db, TransactionTemplate tx, Clock clock, MailSender mail,
                       @Value("${clinic.reminders.from}") String from) {
        this.db = db;
        this.tx = tx;
        this.clock = clock;
        this.mail = mail;
        this.from = from;
    }

    @Scheduled(fixedDelayString = "${clinic.reminders.delay-ms:60000}")
    public void process() {
        var now = LocalDateTime.now(clock);
        var ids = db.queryForList("""
            SELECT id FROM appointments WHERE email IS NOT NULL AND reminded=FALSE
            AND starts_at > ? AND starts_at <= ? ORDER BY starts_at
            """, String.class, now, now.plusHours(24));
        for (String id : ids) {
            try {
                tx.executeWithoutResult(status -> sendIfDue(id));
            } catch (RuntimeException failure) {
                // Do not log the recipient, SMTP response or credentials.
                LOG.warn("Reminder delivery failed for {} ({}). Will retry.", id, failure.getClass().getSimpleName());
            }
        }
    }

    private void sendIfDue(String id) {
        // A cancellation or another worker may have reached this row since the first query.
        var rows = db.query("""
            SELECT email, starts_at FROM appointments WHERE id=? AND reminded=FALSE
            AND email IS NOT NULL FOR UPDATE
            """, (r, i) -> new Recipient(r.getString(1), r.getObject(2, LocalDateTime.class)), id);
        if (rows.isEmpty()) return;
        Recipient target = rows.get(0);
        if (!target.start.isAfter(LocalDateTime.now(clock))) return;
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(target.email);
        message.setSubject("Reminder for your upcoming clinic appointment");
        message.setText("Your appointment is scheduled for " +
            target.start.format(DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")) + " (" + clock.getZone() +
            "). Please contact the clinic if you need to cancel.");
        mail.send(message);
        db.update("UPDATE appointments SET reminded=TRUE, email=NULL WHERE id=?", id);
    }

    private record Recipient(String email, LocalDateTime start) {}
}
