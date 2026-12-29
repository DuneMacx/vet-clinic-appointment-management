# Change notes

clinic-appointment-management is an open source project by Akshay. It is built on Apache 2.0 code credited in [NOTICE.txt](NOTICE.txt). The original author notices and the licence are kept.

## Added

- Appointment API, booking desk, database conflict checks, optional email reminders, tests, documentation and a GitHub Actions build. The visit history API is unchanged.
- Booking page styled as a plain appointment book, with the Atkinson Hyperlegible font.
- Database diagram (database-diagram.png) drawn from the H2 schema.

## Updated from the original code

- Updated throughout to clinic-appointment-management: Maven project, Java packages (`com.akshay.clinicappointmentmanagement`), web address (`/clinic-appointment-management/`), database (`clinic_appointment_management`, user `clinic`) and test files. The login setting is now `clinic.security.enable`.
- pom.xml: mail support, test agent and project details.
- docker-compose.yml: local database ports and temporary root password.
- .gitignore: local settings.
- application.properties: local binding and reminder settings.
- schema.sql for H2, HSQLDB, MySQL and PostgreSQL: appointments table.
- clinic.yml replaces the original GitHub workflows. It makes a build artifact and does not publish images.