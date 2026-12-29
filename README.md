# clinic-appointment-management

An open source project by **Akshay**.

A browser-based booking desk for a veterinary clinic. Choose a pet, vet and day to check live availability, book a time or cancel an upcoming appointment. The schedule includes every vet for the selected date.

This project is open source under the Apache 2.0 licence. Use the sample records for a local demo. Authentication is off by default and the app listens on the local computer. Do not expose it publicly or enter real client data.

## Run on a Mac

1. Install a [Java 21 JDK](https://adoptium.net/temurin/releases/?version=21) if you do not already have one. Choose macOS and the processor for your Mac. Check it with `java -version` in Terminal.
2. Unzip the project. In Finder, right-click the extracted folder and choose **New Terminal at Folder** under Services, or open the folder in VS Code and select **Terminal → New Terminal**.
3. In that folder, run the command below. The Maven wrapper downloads its dependencies on the first run.

```sh
sh mvnw spring-boot:run
```

Open **[the booking desk](http://127.0.0.1:9966/clinic-appointment-management/schedule.html)** when the log says the application started. Keep Terminal open. Press Control+C there to stop. The default H2 database resets when the app stops. No Docker or email account is needed for this demo. On Windows use `mvnw.cmd spring-boot:run` instead.

## Try it in two minutes

1. Pick tomorrow, select a pet and a vet, then click an open time and book.
2. Choose a different pet with the same vet. The booked time is unavailable.
3. Choose the original pet with another vet. The same time is unavailable for that pet too.
4. Click **Cancel** in the schedule, then **Cancel visit**. The time is free again.
5. For a race test open two tabs before booking. The second submission gets a conflict and refreshes its slots.

The demo uses 30-minute slots every day from 09:00 to 17:00, with the last start at 16:30. Times use Asia/Kolkata. Set `CLINIC_ZONE` before first use to change this. Stored dates and times use local clinic time, so keep the zone fixed for an existing database.

## Switch to MySQL

Stop the demo first. With Docker Desktop running, use the following command from the project root. The bundled Compose file provides MySQL 8.4 on local port 3306.

```sh
SPRING_PROFILES_ACTIVE=mysql,spring-data-jpa sh mvnw spring-boot:run
```

For an existing MySQL server, use a **dedicated empty demo database** named `clinic_appointment_management`. The sample app initializes tables and inserts sample records on startup. The database user must be able to create tables and read and write records. On macOS with zsh, run these commands in Terminal.

```sh
export SPRING_PROFILES_ACTIVE=mysql,spring-data-jpa
export SPRING_DOCKER_COMPOSE_ENABLED=false
export MYSQL_URL='jdbc:mysql://127.0.0.1:3306/clinic_appointment_management'
export MYSQL_USER=clinic
read -s "MYSQL_PASS?MySQL password: "
export MYSQL_PASS
sh mvnw spring-boot:run
```

Use a new Terminal session to go back to the defaults. Keep database and SMTP credentials outside Git.

## Optional email reminders

Reminders are off by default. To try them without sending external email, run a local SMTP test inbox such as Mailpit on port 1025. Then start the app from another terminal.

```sh
CLINIC_REMINDERS_ENABLED=true CLINIC_REMINDERS_FROM=clinic@example.test \
SPRING_MAIL_HOST=127.0.0.1 SPRING_MAIL_PORT=1025 sh mvnw spring-boot:run
```

Enter a sample address when booking. While the app is running, it checks every minute for upcoming bookings within 24 hours. It skips cancelled bookings, retries failed sends, and clears the recipient after successful delivery. A row lock coordinates competing workers. An SMTP delivery followed by a database commit failure could still lead to a duplicate. This is a demo, without a production mail queue or bounce handling.

## How it works

- [AppointmentService](src/main/java/com/akshay/clinicappointmentmanagement/appointment/AppointmentService.java) checks availability and enforces opening hours. The database enforces unique vet/time and pet/time pairs even under concurrent requests.
- [AppointmentController](src/main/java/com/akshay/clinicappointmentmanagement/appointment/AppointmentController.java) returns HTTP 201 for new bookings, 409 for conflicts, 400 for invalid inputs and 404 for missing records. Cancellation deletes the reservation. The existing visit history stays separate.
- [ReminderJob](src/main/java/com/akshay/clinicappointmentmanagement/appointment/ReminderJob.java) sends optional email. The browser never receives the recipient addresses in the schedule.
- [Schedule UI](src/main/resources/static/schedule.html) uses plain HTML, CSS and JavaScript. No frontend build is required.
- [MySQL schema](src/main/resources/db/mysql/schema.sql) contains the constraints. H2, HSQLDB and PostgreSQL schema files also include the appointments table.

### API

Open [Swagger UI](http://127.0.0.1:9966/clinic-appointment-management/swagger-ui/index.html) for the running API. Paths below are relative to `/clinic-appointment-management/api/appointments`.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/options` | Read available pets, vets, zone and reminder settings |
| GET | `/slots?vetId=1&petId=1&date=YYYY-MM-DD` | Show all 16 slots and their status |
| GET | `?date=YYYY-MM-DD` | List the day's appointments |
| POST | base path | Book with JSON fields `vetId`, `petId`, `date`, `time` (HH:mm), and optional `email` |
| DELETE | `/{id}` | Cancel an upcoming appointment and return 204 |

### Database

![Database diagram](database-diagram.png)

H2 is the default. Set `spring.profiles.active` in `application.properties` to `hsqldb,spring-data-jpa`, `mysql,spring-data-jpa` or `postgres,spring-data-jpa` to use another one. With H2 you can look at the data at `/clinic-appointment-management/h2-console` using the JDBC URL `jdbc:h2:mem:clinic_appointment_management`, user `sa` and no password.

### Login

Login is off by default. Set `clinic.security.enable=true` in `application.properties` to turn on basic authentication. The sample user is `admin` with password `admin`. Change it before real use.

### Tests and GitHub Actions

```sh
sh mvnw -Dtest=AppointmentTests test
sh mvnw clean verify
```

[Appointment tests](src/test/java/com/akshay/clinicappointmentmanagement/appointment/AppointmentTests.java) use a fixed clock and disposable H2 databases. With the app running, use `python3 scripts/check-booking.py` in a second terminal to check the HTTP flow against the sample database. This creates and removes a test appointment.

[GitHub Actions](.github/workflows/clinic.yml) runs Maven verification, starts the packaged app against a temporary MySQL service and exercises the booking flow. A passing job makes a downloadable JAR available for seven days. The workflow does not deploy a public server.
