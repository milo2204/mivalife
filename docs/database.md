# MIVA LIFE database

PostgreSQL. Tables are created and changed only by Flyway migrations in
`backend/src/main/resources/db/migration` (they run automatically when the app starts).
Each table has a matching JPA entity and repository in `backend/src/main/java/com/miva/domain`.

Covers: classes and schedule, instructors, students and bookings, and the website's contact form.
Memberships, class packs and payments are not part of it yet.

```mermaid
erDiagram
    class_category ||--o{ dance_class : groups
    dance_class ||--o{ class_schedule : "weekly slots"
    instructor |o--o{ class_schedule : "usually teaches"
    dance_class ||--o{ class_session : "dated occurrences"
    class_schedule |o--o{ class_session : generates
    instructor |o--o{ class_session : teaches
    class_session ||--o{ booking : "spots in"
    student ||--o{ booking : makes
    student |o--o{ inquiry : "converted from"
```

| Table | Entity | What it holds |
|---|---|---|
| `class_category` | `ClassCategory` | Groups shown as website filters ("Barre & Ballet", "Latin & Urban") |
| `dance_class` | `DanceClassEntity` | A class style; `slug` is the id the API uses (`/api/classes/bachata`) |
| `instructor` | `Instructor` | People who teach |
| `class_schedule` | `ClassSchedule` | Weekly recurring slot and its usual instructor; `day_of_week` 1 = Monday ... 7 = Sunday |
| `class_session` | `ClassSession` | One dated class, the thing students book; one-off workshops have no schedule |
| `student` | `Student` | Students, with emergency contact and waiver date |
| `booking` | `Booking` | A student's spot in a session (also the waitlist) |
| `inquiry` | `InquiryEntity` | Contact-form messages from the website |

## Rules the database enforces

- A student can book the same session only once.
- Statuses only accept their listed values (for example a booking is `BOOKED`, `WAITLISTED`, `CANCELLED`, `ATTENDED` or `NO_SHOW`).
- A session must end after it starts; a schedule's end date can't be before its start date.
- `day_of_week` must be 1 to 7.
- Student and instructor emails are unique.
- Every reference must point to an existing row (no booking for a missing session, and so on).

## Changing the database later

Never edit a migration that has already run (Flyway checks them and refuses to start).
Add a new file with the next number instead, for example
`V3__add_room_to_class_session.sql`, plus the matching field in the entity.

The sample classes and times are in `V2__seed_classes.sql`. You can still edit that file
before the first deploy; after it has run, put changes in a new migration.

## Useful queries on the server

```bash
# New contact-form messages
sudo -u postgres psql miva -c "SELECT created_at, name, email, interested_in, message FROM inquiry WHERE status = 'NEW' ORDER BY created_at DESC;"

# Which migrations have run
sudo -u postgres psql miva -c "SELECT version, description, installed_on, success FROM flyway_schema_history ORDER BY installed_rank;"
```
