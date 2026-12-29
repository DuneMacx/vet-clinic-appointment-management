package com.akshay.clinicappointmentmanagement.appointment;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mail.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Part of clinic-appointment-management, an open source project by Akshay.
 *
 * @author Akshay
 */
class AppointmentTests {
    private final Clock clock = Clock.fixed(Instant.parse("2027-01-04T05:00:00Z"), ZoneId.of("Asia/Kolkata"));
    private final LocalDate today = LocalDate.now(clock);
    private final LocalDate tomorrow = today.plusDays(1);
    private JdbcTemplate db;
    private TransactionTemplate tx;
    private AppointmentService service;
    private MockMvc api;

    @BeforeEach
    void setUp() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        new ResourceDatabasePopulator(new ClassPathResource("db/h2/schema.sql"),
            new ClassPathResource("db/h2/data.sql")).execute(ds);
        db = new JdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        service = new AppointmentService(db, clock, true);
        api = MockMvcBuilders.standaloneSetup(new AppointmentController(service)).build();
    }

    @AfterEach
    void tearDown() {
        db.execute("SHUTDOWN");
    }

    private AppointmentService.Booking booking(int vet, int pet, String time) {
        return new AppointmentService.Booking(vet, pet, tomorrow, time, "owner@example.test");
    }

    @Test
    void reportsClinicTimeAndHours() {
        assertEquals("Asia/Kolkata", service.setup().zone());
        var slots = service.slots(1, 1, today);
        assertEquals(16, slots.size());
        assertEquals("Past", slots.get(3).status()); // Exactly 10:30
        assertEquals("Available", slots.get(4).status());
        assertEquals("16:30", slots.get(15).time());
    }

    @Test
    void rejectsPastOffGridAndAfterHours() {
        assertThrows(IllegalArgumentException.class, () -> service.book(
            new AppointmentService.Booking(1, 1, today, "10:00", null)));
        for (String time : List.of("09:01", "08:30", "17:00", "23:59")) {
            assertThrows(IllegalArgumentException.class, () -> service.book(booking(1, 1, time)));
        }
    }

    @Test
    void detectsBusyPetAndVetAndReleasesSlot() {
        var first = service.book(booking(1, 1, "09:00"));
        assertEquals("Booked", service.slots(1, 2, tomorrow).get(0).status());
        assertEquals("Pet busy", service.slots(2, 1, tomorrow).get(0).status());
        assertThrows(IllegalStateException.class, () -> service.book(booking(1, 2, "09:00")));
        assertThrows(IllegalStateException.class, () -> service.book(booking(2, 1, "09:00")));
        service.book(booking(2, 2, "09:00"));
        service.cancel(first.id());
        assertThrows(NoSuchElementException.class, () -> service.cancel(first.id()));
        assertEquals("Available", service.slots(1, 1, tomorrow).get(0).status());
        service.book(booking(1, 1, "09:00"));
        assertEquals(2, service.schedule(tomorrow).size());
    }

    @Test
    void concurrentRequestsHaveOneWinner() throws Exception {
        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> attempt = () -> tx.execute(status -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    service.book(booking(1, 1, "09:30"));
                    return true;
                } catch (IllegalStateException conflict) {
                    status.setRollbackOnly();
                    return false;
                } catch (Exception unexpected) {
                    throw new AssertionError(unexpected);
                }
            });
            var a = pool.submit(attempt);
            var b = pool.submit(attempt);
            assertNotEquals(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS));
            assertEquals(1, service.schedule(tomorrow).size());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void rejectsUnknownParticipantsAndDisabledEmail() {
        assertThrows(NoSuchElementException.class, () -> service.book(booking(999, 1, "10:00")));
        assertThrows(NoSuchElementException.class, () -> service.book(booking(1, 999, "10:00")));
        var disabled = new AppointmentService(db, clock, false);
        assertThrows(IllegalArgumentException.class, () -> disabled.book(booking(1, 1, "10:00")));
    }

    @Test
    void sendsOnceWithin24HoursAndSkipsCancelledAndLaterSlots() {
        var mailbox = new ArrayList<SimpleMailMessage>();
        var job = job(messages -> mailbox.addAll(Arrays.asList(messages)));
        service.book(booking(1, 1, "10:30"));
        service.book(booking(1, 1, "11:00"));
        service.cancel(service.book(booking(1, 1, "09:00")).id());
        job.process();
        job.process();
        assertEquals(1, mailbox.size());
        assertTrue(mailbox.get(0).getText().contains("2027-01-05 10:30"));
        assertEquals("sent", service.schedule(tomorrow).get(0).reminder());
        assertEquals("pending", service.schedule(tomorrow).get(1).reminder());
        assertEquals(0, db.queryForObject("SELECT count(*) FROM appointments WHERE reminded AND email IS NOT NULL", Integer.class));
    }

    private ReminderJob job(java.util.function.Consumer<SimpleMailMessage[]> send) {
        MailSender sender = new MailSender() {
            public void send(SimpleMailMessage message) { send.accept(new SimpleMailMessage[]{message}); }
            public void send(SimpleMailMessage... messages) { send.accept(messages); }
        };
        return new ReminderJob(db, tx, clock, sender, "clinic@example.test");
    }

    @Test
    void retriesAfterMailFailure() {
        var attempts = new AtomicInteger();
        var job = job(messages -> {
            if (attempts.incrementAndGet() == 1) throw new MailSendException("offline");
        });
        service.book(booking(1, 1, "10:00"));
        job.process();
        assertEquals("pending", service.schedule(tomorrow).get(0).reminder());
        job.process();
        assertEquals("sent", service.schedule(tomorrow).get(0).reminder());
    }

    @Test
    void checksHttpStatusesAndKeepsEmailPrivate() throws Exception {
        String json = """
            {"vetId":1,"petId":1,"date":"2027-01-05","time":"11:00","email":"owner@example.test"}
            """;
        String path = "/api/appointments";
        api.perform(post(path).contentType("application/json").content(json))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.email").doesNotExist());
        api.perform(post(path).contentType("application/json").content(json)).andExpect(status().isConflict());
        api.perform(post(path).contentType("application/json").content(json.replace("owner@", "")))
            .andExpect(status().isBadRequest());
        api.perform(get(path + "/slots").param("date", "bad")).andExpect(status().isBadRequest());
        api.perform(get(path).param("date", tomorrow.toString())).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].pet").value("Leo")).andExpect(jsonPath("$[0].email").doesNotExist());
        String id = service.schedule(tomorrow).get(0).id();
        api.perform(delete(path + "/" + id)).andExpect(status().isNoContent());
        api.perform(delete(path + "/" + id)).andExpect(status().isNotFound());
    }
}
