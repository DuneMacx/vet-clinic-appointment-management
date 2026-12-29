package com.akshay.clinicappointmentmanagement.appointment;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Part of clinic-appointment-management, an open source project by Akshay.
 *
 * @author Akshay
 */
@Service
public class AppointmentService {
    public record Booking(@Positive int vetId, @Positive int petId, @NotNull LocalDate date,
                          @NotBlank @Pattern(regexp = "[0-2][0-9]:[0-5][0-9]") String time,
                          @Email @Size(max = 254) String email) {}
    public record Appointment(String id, int vetId, int petId, String vet, String pet,
                              LocalDate date, String time, String reminder, boolean upcoming) {}
    public record Option(int id, String label) {}
    public record Setup(List<Option> vets, List<Option> pets, LocalDate today, String zone, boolean reminders) {}
    public record Slot(String time, String status) {}

    private final JdbcTemplate db;
    private final Clock clock;
    private final boolean reminders;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String SELECT = """
        SELECT a.id, a.vet_id, a.pet_id, a.starts_at, v.first_name, v.last_name, p.name,
               CASE WHEN a.reminded THEN 'sent' WHEN a.email IS NULL THEN 'off' ELSE 'pending' END AS reminder
        FROM appointments a JOIN vets v ON a.vet_id=v.id JOIN pets p ON a.pet_id=p.id
        """;

    public AppointmentService(JdbcTemplate db, Clock clock, @Value("${clinic.reminders.enabled:false}") boolean reminders) {
        this.db = db;
        this.clock = clock;
        this.reminders = reminders;
    }

    public Setup setup() {
        var vets = db.query("SELECT id, first_name, last_name FROM vets ORDER BY last_name, first_name",
            (r, i) -> new Option(r.getInt(1), r.getString(2) + " " + r.getString(3)));
        var pets = db.query("""
            SELECT p.id, p.name, o.first_name, o.last_name FROM pets p
            JOIN owners o ON o.id=p.owner_id ORDER BY p.name, p.id
            """, (r, i) -> new Option(r.getInt(1), r.getString(2) + " · " + r.getString(3) + " " + r.getString(4)));
        return new Setup(vets, pets, LocalDate.now(clock), clock.getZone().getId(), reminders);
    }

    private Appointment map(java.sql.ResultSet r, int row) throws java.sql.SQLException {
        var start = r.getObject("starts_at", LocalDateTime.class);
        return new Appointment(r.getString("id"), r.getInt("vet_id"), r.getInt("pet_id"),
            r.getString("first_name") + " " + r.getString("last_name"), r.getString("name"),
            start.toLocalDate(), start.format(TIME), r.getString("reminder"), start.isAfter(LocalDateTime.now(clock)));
    }

    public List<Appointment> schedule(LocalDate date) {
        return db.query(SELECT + " WHERE a.starts_at >= ? AND a.starts_at < ? ORDER BY a.starts_at, a.vet_id",
            this::map, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    public List<Slot> slots(int vetId, int petId, LocalDate date) {
        if (db.queryForObject("SELECT count(*) FROM vets WHERE id=?", Integer.class, vetId) == 0 ||
            db.queryForObject("SELECT count(*) FROM pets WHERE id=?", Integer.class, petId) == 0) {
            throw new NoSuchElementException("Select a registered vet and pet.");
        }
        var busy = new HashMap<String, String>();
        for (var a : schedule(date)) {
            if (a.petId == petId) busy.put(a.time, "Pet busy");
            if (a.vetId == vetId) busy.put(a.time, "Booked");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<Slot> result = new ArrayList<>();
        for (var start = date.atTime(9, 0); start.isBefore(date.atTime(17, 0)); start = start.plusMinutes(30)) {
            String time = start.format(TIME);
            result.add(new Slot(time, !start.isAfter(now) ? "Past" : busy.getOrDefault(time, "Available")));
        }
        return result;
    }

    @Transactional
    public Appointment book(Booking req) {
        var slot = slots(req.vetId, req.petId, req.date).stream()
            .filter(s -> s.time.equals(req.time)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Choose a half-hour slot from 09:00 through 16:30."));
        if ("Past".equals(slot.status)) throw new IllegalArgumentException("Choose a future appointment.");
        if (!"Available".equals(slot.status)) throw conflict();
        String email = req.email == null || req.email.isBlank() ? null : req.email.trim();
        if (email != null && !reminders) throw new IllegalArgumentException("Email reminders are disabled.");
        String id = UUID.randomUUID().toString();
        LocalDateTime start = req.date.atTime(LocalTime.parse(req.time, TIME));
        // Two concurrent requests can both see an available slot. The two unique keys decide the winner.
        try {
            db.update("INSERT INTO appointments(id, vet_id, pet_id, starts_at, email) VALUES (?,?,?,?,?)",
                id, req.vetId, req.petId, start, email);
        } catch (DataIntegrityViolationException ex) {
            throw conflict();
        }
        return db.queryForObject(SELECT + " WHERE a.id=?", this::map, id);
    }

    private IllegalStateException conflict() {
        return new IllegalStateException("The vet or pet is already booked. Choose another slot.");
    }

    public void cancel(String id) {
        if (db.update("DELETE FROM appointments WHERE id=? AND starts_at > ?", id, LocalDateTime.now(clock)) == 0) {
            throw new NoSuchElementException("No upcoming appointment with that ID.");
        }
    }
}
