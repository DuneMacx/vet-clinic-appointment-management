package com.akshay.clinicappointmentmanagement.appointment;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import com.akshay.clinicappointmentmanagement.appointment.AppointmentService.*;

/**
 * Part of clinic-appointment-management, an open source project by Akshay.
 *
 * @author Akshay
 */
@RestController
@RequestMapping("/api/appointments")
@PreAuthorize("hasRole(@roles.OWNER_ADMIN)")
public class AppointmentController {
    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @GetMapping("/options")
    public Setup options() {
        return service.setup();
    }

    @GetMapping("/slots")
    public List<Slot> slots(@RequestParam int vetId, @RequestParam int petId, @RequestParam LocalDate date) {
        return service.slots(vetId, petId, date);
    }

    @GetMapping
    public List<Appointment> list(@RequestParam LocalDate date) {
        return service.schedule(date);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment book(@Valid @RequestBody Booking booking) {
        return service.book(booking);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable String id) {
        service.cancel(id);
    }

    @ExceptionHandler({IllegalArgumentException.class, NoSuchElementException.class, IllegalStateException.class})
    ProblemDetail problem(RuntimeException ex) {
        var status = ex instanceof NoSuchElementException ? HttpStatus.NOT_FOUND :
            ex instanceof IllegalStateException ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        return ProblemDetail.forStatusAndDetail(status, ex.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, ServletRequestBindingException.class,
        MethodArgumentTypeMismatchException.class, org.springframework.web.bind.MethodArgumentNotValidException.class})
    ProblemDetail invalid() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            "Check the vet, pet, date (YYYY-MM-DD), time (HH:mm) and optional email.");
    }
}
