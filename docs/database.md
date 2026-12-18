# MIVA LIFE database

PostgreSQL. Tables are created and changed only by Flyway migrations in
`backend/src/main/resources/db/migration` (they run automatically when the app starts).
Each table has a matching JPA entity and repository in `backend/src/main/java/com/miva/domain`.

Covers: classes and schedule, instructors, students and bookings, the website's contact form,
sign-in accounts with roles and permissions, and the months open for registration.
Memberships, class packs and payments are not part of it yet.

```mermaid
erDiagram
    class_category ||--o{ dance_class : groups
    dance_class ||--o{ class_schedule : "weekly slots"
    dance_class ||--o| class_image : "card photo"
    instructor |o--o{ class_schedule : "usually teaches"
    dance_class ||--o{ class_session : "dated occurrences"
    class_schedule |o--o{ class_session : generates
    instructor |o--o{ class_session : teaches
    class_session ||--o{ booking : "spots in"
    student ||--o{ booking : makes
    student |o--o{ inquiry : "converted from"
    role |o--o{ role : "inherits from (parent_role_id)"
    role ||--o{ role_permission : grants
    permission ||--o{ role_permission : "granted by"
    role ||--o{ users : "has"
    student |o--o| users : "signs in as"
    instructor |o--o| users : "signs in as"
    users |o--o{ registration_month : opened
    announcement ||--o| announcement_image : "slide image"
```

| Table | Entity | What it holds |
|---|---|---|
| [`class_category`](#class_category) | `ClassCategory` | Groups shown as website filters ("Barre & Ballet", "Latin & Urban") |
| [`dance_class`](#dance_class) | `DanceClassEntity` | A class style; `slug` is the id the API uses (`/api/classes/bachata`) |
| [`class_image`](#class_image) | `ClassImage` | The photo on a class's card, if it has one |
| [`instructor`](#instructor) | `Instructor` | People who teach |
| [`class_schedule`](#class_schedule) | `ClassSchedule` | Weekly recurring slot and its usual instructor |
| [`class_session`](#class_session) | `ClassSession` | One dated class, the thing students book |
| [`student`](#student) | `Student` | Students, with emergency contact and waiver date |
| [`booking`](#booking) | `Booking` | A student's spot in a session (also the waitlist) |
| [`inquiry`](#inquiry) | `InquiryEntity` | Contact-form messages from the website |
| [`role`](#role-permission-and-role_permission) | `Role` | `ADMIN`, `INSTRUCTOR`, `STUDENT`; each inherits its parent role's permissions |
| [`permission`](#role-permission-and-role_permission) | `Permission` | Things a signed-in user may do, e.g. `classes.manage` |
| [`role_permission`](#role-permission-and-role_permission) | (in `Role`) | Which permissions each role gets directly |
| [`users`](#users) | `AppUser` | People who can sign in (the admin page), with their role |
| [`registration_month`](#registration_month) | `RegistrationMonth` | Months open for student registration |
| [`announcement`](#announcement-and-announcement_image) | `Announcement` | Slides of the home page's announcements carousel |
| [`announcement_image`](#announcement-and-announcement_image) | `AnnouncementImage` | A slide's image, if it has one |

## Running the queries

```bash
# On your laptop
psql -h localhost -U miva -d miva

# On the server
sudo -u postgres psql miva
```

Notes that apply to every table:

- `id` columns are filled in automatically; never insert them yourself.
- The examples find rows by a readable key (a class `slug`, a student `email`) instead of an `id`,
  so you can run them as they are.
- Times are stored in UTC (`TIMESTAMP WITH TIME ZONE`). The examples write and read them in the
  studio's time zone with `AT TIME ZONE 'America/New_York'`.
- **Deleting:** rows that other tables point to can't be deleted (the database refuses, which
  protects your history). For classes, instructors and time slots, set `active = false` instead;
  the website stops showing them. Delete only test rows or rows nothing refers to.
- To try an example without keeping the result, wrap it in `BEGIN;` ... `ROLLBACK;`.

---

## class_category

Groups of classes shown as filters on the website.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `slug` | VARCHAR(60) | yes | | Unique short key, e.g. `latin-urban` |
| `name` | VARCHAR(100) | yes | | Shown on the website, e.g. `Latin & Urban` |
| `sort_order` | INTEGER | yes | `0` | Order of the filter buttons (lowest first) |

```sql
-- Create
INSERT INTO class_category (slug, name, sort_order)
VALUES ('workshops', 'Workshops', 3);

-- Read: all categories in display order
SELECT id, slug, name, sort_order
FROM class_category
ORDER BY sort_order;

-- Read: categories with how many active classes each has
SELECT cc.name, count(dc.id) AS active_classes
FROM class_category cc
LEFT JOIN dance_class dc ON dc.category_id = cc.id AND dc.active
GROUP BY cc.name, cc.sort_order
ORDER BY cc.sort_order;

-- Update
UPDATE class_category
SET name = 'Workshops & Events', sort_order = 4
WHERE slug = 'workshops';

-- Delete (only works while no class uses the category)
DELETE FROM class_category
WHERE slug = 'workshops';
```

---

## dance_class

A class style the studio teaches. The website shows every class with `active = true`.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `slug` | VARCHAR(60) | yes | | Unique; the id the API and website use, e.g. `bachata` |
| `name` | VARCHAR(100) | yes | | e.g. `Bachata` |
| `category_id` | BIGINT | yes | | Points to `class_category.id` |
| `description` | VARCHAR(1000) | yes | | One or two sentences for the website |
| `level` | VARCHAR(60) | yes | | Free text, e.g. `All levels`, `Beginner` |
| `duration_min` | INTEGER | yes | | Length in minutes; must be greater than 0 |
| `default_capacity` | INTEGER | yes | `20` | Students per session unless a slot says otherwise; greater than 0 |
| `price` | NUMERIC(8,2) | no | | Cost of one class in US dollars, e.g. `18.00`; 0 or more. Set on the admin page (required when adding a class); NULL = not set yet (classes from before migration V4) |
| `price_4_classes` | NUMERIC(8,2) | no | | Cost of **each** class when the student takes 4 classes, in US dollars, e.g. `16.00` (4 classes = 4 × 16.00 = 64.00); 0 or more. Set on the admin page ("Cost per 4 classes", required when adding a class); NULL = not set yet (classes from before migration V5) |
| `active` | BOOLEAN | yes | `true` | `false` hides the class from the website |
| `sort_order` | INTEGER | yes | `0` | Order on the website (lowest first) |
| `created_at` | TIMESTAMP WITH TIME ZONE | yes | now | When the row was added |
| `image_updated_at` | TIMESTAMP WITH TIME ZONE | no | | When the card's photo (`class_image`) was last uploaded; NULL = no photo. Part of the photo's address (`/api/classes/bachata/image?v=…`), so browsers load a new photo as soon as it changes |
| `register_mixed` | BOOLEAN | yes | `false` | The class card's button on the website, set on the admin page (Classes → Edit, "Button on the class card"): `FALSE` = **Register** (this class's calendar only), `TRUE` = **Register mixed classes** (one calendar with every class). Migration V17 |

```sql
-- Create
INSERT INTO dance_class (slug, name, category_id, description, level, duration_min, default_capacity, sort_order)
VALUES (
    'salsa', 'Salsa',
    (SELECT id FROM class_category WHERE slug = 'latin-urban'),
    'On1 salsa basics: timing, turns and shines.',
    'Beginner', 60, 16, 7
);

-- Read: classes as the website shows them, with their category
SELECT dc.slug, dc.name, cc.name AS category, dc.level, dc.duration_min, dc.default_capacity
FROM dance_class dc
JOIN class_category cc ON cc.id = dc.category_id
WHERE dc.active
ORDER BY dc.sort_order;

-- Read: one class with its current weekly time slots
SELECT dc.name,
       to_char(cs.start_time, 'HH12:MI AM') AS starts,
       CASE cs.day_of_week WHEN 1 THEN 'Mon' WHEN 2 THEN 'Tue' WHEN 3 THEN 'Wed'
            WHEN 4 THEN 'Thu' WHEN 5 THEN 'Fri' WHEN 6 THEN 'Sat' ELSE 'Sun' END AS day
FROM dance_class dc
JOIN class_schedule cs ON cs.dance_class_id = dc.id AND cs.active
WHERE dc.slug = 'bachata'
ORDER BY cs.day_of_week, cs.start_time;

-- Update
UPDATE dance_class
SET description = 'On1 salsa: timing, turns, shines and partner work.',
    level = 'Beginner to intermediate'
WHERE slug = 'salsa';

-- Update: hide a class from the website (preferred over deleting)
UPDATE dance_class SET active = false WHERE slug = 'salsa';

-- Delete (only works while the class has no time slots or sessions)
DELETE FROM dance_class
WHERE slug = 'salsa';
```

## class_image

The photo on a class's card, uploaded on the admin page (Classes → Add photo). At most one per class.
Kept apart from `dance_class` so the class list never loads the image itself. Deleting the class
deletes its photo (`ON DELETE CASCADE`). The website loads it from `/api/classes/{slug}/image`.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `dance_class_id` | BIGINT | yes | | Primary key; points to `dance_class.id` |
| `content_type` | VARCHAR(30) | yes | | `image/jpeg`, `image/png` or `image/webp`, checked from the file's bytes |
| `data` | BYTEA | yes | | The image, at most 5 MB (usually much less: the admin page shrinks it) |

```sql
-- Which classes have a photo, and how big
SELECT dc.slug, ci.content_type, pg_size_pretty(length(ci.data)::bigint) AS size, dc.image_updated_at
FROM class_image ci
JOIN dance_class dc ON dc.id = ci.dance_class_id
ORDER BY dc.sort_order;

-- Remove a photo (do both, so the website stops asking for it)
DELETE FROM class_image WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'salsa');
UPDATE dance_class SET image_updated_at = NULL WHERE slug = 'salsa';
```

---

## instructor

People who teach. Linked to time slots (who usually teaches) and sessions (who teaches that day).

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `first_name` | VARCHAR(60) | yes | | |
| `last_name` | VARCHAR(60) | yes | | |
| `email` | VARCHAR(200) | no | | Unique when filled in |
| `phone` | VARCHAR(30) | no | | |
| `bio` | VARCHAR(2000) | no | | For a future "Meet the instructors" section |
| `photo_url` | VARCHAR(500) | no | | e.g. `/instructors/miguel.jpg` |
| `active` | BOOLEAN | yes | `true` | `false` for someone who no longer teaches |
| `created_at` | TIMESTAMP WITH TIME ZONE | yes | now | When the row was added |

```sql
-- Create
INSERT INTO instructor (first_name, last_name, email, phone, bio)
VALUES ('Miguel', 'German', 'miguel@example.com', '407-555-0101',
        'Co-founder of MIVA LIFE. Teaches Latin and urban styles.');

-- Read: active instructors
SELECT id, first_name || ' ' || last_name AS instructor, email, phone
FROM instructor
WHERE active
ORDER BY first_name;

-- Read: each instructor's weekly slots
SELECT i.first_name || ' ' || i.last_name AS instructor, dc.name AS class,
       cs.day_of_week, to_char(cs.start_time, 'HH12:MI AM') AS starts
FROM instructor i
JOIN class_schedule cs ON cs.instructor_id = i.id AND cs.active
JOIN dance_class dc ON dc.id = cs.dance_class_id
ORDER BY instructor, cs.day_of_week, cs.start_time;

-- Update
UPDATE instructor
SET phone = '407-555-0199', photo_url = '/instructors/miguel.jpg'
WHERE email = 'miguel@example.com';

-- Update: stop listing someone (preferred over deleting)
UPDATE instructor SET active = false WHERE email = 'miguel@example.com';

-- Delete (only works while no time slot or session refers to them)
DELETE FROM instructor
WHERE email = 'miguel@example.com';
```

---

## class_schedule

A weekly recurring time slot, e.g. "Bachata, Tuesdays 7:30 PM". The website lists the slots that
are active and whose dates include today.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `dance_class_id` | BIGINT | yes | | Points to `dance_class.id` |
| `instructor_id` | BIGINT | no | | Points to `instructor.id`; who usually teaches it |
| `day_of_week` | INTEGER | yes | | 1 = Monday ... 7 = Sunday |
| `start_time` | TIME | yes | | Local studio time, e.g. `19:30` |
| `duration_min` | INTEGER | no | | Empty = use the class's `duration_min` |
| `capacity` | INTEGER | no | | Empty = use the class's `default_capacity` |
| `valid_from` | DATE | yes | today | First date the slot runs |
| `valid_until` | DATE | no | | Last date; empty = no end. Can't be before `valid_from` |
| `active` | BOOLEAN | yes | `true` | `false` removes the slot from the website |

```sql
-- Create: Bachata on Sundays at 4:00 PM, taught by Miguel, from January 2027
INSERT INTO class_schedule (dance_class_id, instructor_id, day_of_week, start_time, valid_from)
VALUES (
    (SELECT id FROM dance_class WHERE slug = 'bachata'),
    (SELECT id FROM instructor WHERE email = 'miguel@example.com'),
    7, '16:00', DATE '2027-01-03'
);

-- Read: the full weekly timetable
SELECT CASE cs.day_of_week WHEN 1 THEN 'Mon' WHEN 2 THEN 'Tue' WHEN 3 THEN 'Wed'
            WHEN 4 THEN 'Thu' WHEN 5 THEN 'Fri' WHEN 6 THEN 'Sat' ELSE 'Sun' END AS day,
       to_char(cs.start_time, 'HH12:MI AM') AS starts,
       dc.name AS class,
       COALESCE(cs.duration_min, dc.duration_min) AS minutes,
       COALESCE(cs.capacity, dc.default_capacity) AS capacity,
       COALESCE(i.first_name, '-') AS instructor
FROM class_schedule cs
JOIN dance_class dc ON dc.id = cs.dance_class_id
LEFT JOIN instructor i ON i.id = cs.instructor_id
WHERE cs.active
  AND cs.valid_from <= CURRENT_DATE
  AND (cs.valid_until IS NULL OR cs.valid_until >= CURRENT_DATE)
ORDER BY cs.day_of_week, cs.start_time;

-- Update: assign the instructor for all Bachata slots
UPDATE class_schedule
SET instructor_id = (SELECT id FROM instructor WHERE email = 'miguel@example.com')
WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata');

-- Update: move a slot to a new time
UPDATE class_schedule
SET start_time = '17:00'
WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
  AND day_of_week = 7;

-- Update: end a slot after a date (keeps its history; preferred over deleting)
UPDATE class_schedule
SET valid_until = DATE '2027-03-31'
WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
  AND day_of_week = 7;

-- Delete (only works while no session was created from the slot)
DELETE FROM class_schedule
WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
  AND day_of_week = 7;
```

---

## class_session

One dated occurrence of a class: what students book. Usually created from a weekly slot;
`schedule_id` is empty for one-off events such as workshops.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `schedule_id` | BIGINT | no | | Points to `class_schedule.id`; empty for one-off sessions |
| `dance_class_id` | BIGINT | yes | | Points to `dance_class.id` |
| `instructor_id` | BIGINT | no | | Points to `instructor.id`; who teaches this particular day |
| `starts_at` | TIMESTAMP WITH TIME ZONE | yes | | Stored in UTC |
| `ends_at` | TIMESTAMP WITH TIME ZONE | yes | | Must be after `starts_at` |
| `capacity` | INTEGER | yes | | Spots available; greater than 0 |
| `status` | VARCHAR(20) | yes | `SCHEDULED` | `SCHEDULED`, `CANCELLED` or `COMPLETED` |
| `notes` | VARCHAR(1000) | no | | e.g. "Substitute teacher" |

The same slot can't have two sessions at the same start time.

```sql
-- Create: every session from the weekly slots for one week (Monday to Sunday).
-- Safe to run twice: sessions that already exist are skipped.
INSERT INTO class_session (schedule_id, dance_class_id, instructor_id, starts_at, ends_at, capacity)
SELECT cs.id, cs.dance_class_id, cs.instructor_id,
       (d.day + cs.start_time) AT TIME ZONE 'America/New_York',
       (d.day + cs.start_time + make_interval(mins => COALESCE(cs.duration_min, dc.duration_min)))
           AT TIME ZONE 'America/New_York',
       COALESCE(cs.capacity, dc.default_capacity)
FROM generate_series(DATE '2026-12-07', DATE '2026-12-13', INTERVAL '1 day') AS d(day)
JOIN class_schedule cs ON cs.day_of_week = EXTRACT(ISODOW FROM d.day)
                      AND cs.active
                      AND cs.valid_from <= d.day::date
                      AND (cs.valid_until IS NULL OR cs.valid_until >= d.day::date)
JOIN dance_class dc ON dc.id = cs.dance_class_id AND dc.active
ON CONFLICT (schedule_id, starts_at) DO NOTHING;

-- Create: a one-off workshop
INSERT INTO class_session (dance_class_id, instructor_id, starts_at, ends_at, capacity, notes)
VALUES (
    (SELECT id FROM dance_class WHERE slug = 'bachata'),
    (SELECT id FROM instructor WHERE email = 'miguel@example.com'),
    TIMESTAMPTZ '2026-12-19 14:00 America/New_York',
    TIMESTAMPTZ '2026-12-19 16:00 America/New_York',
    24, 'Holiday bachata workshop'
);

-- Read: one week's timetable with spots left
SELECT to_char(s.starts_at AT TIME ZONE 'America/New_York', 'Dy Mon DD  HH12:MI AM') AS starts,
       dc.name AS class,
       COALESCE(i.first_name, '-') AS instructor,
       s.status,
       s.capacity - count(b.id) FILTER (WHERE b.status IN ('BOOKED', 'ATTENDED')) AS spots_left
FROM class_session s
JOIN dance_class dc ON dc.id = s.dance_class_id
LEFT JOIN instructor i ON i.id = s.instructor_id
LEFT JOIN booking b ON b.session_id = s.id
WHERE s.starts_at >= TIMESTAMPTZ '2026-12-07 00:00 America/New_York'
  AND s.starts_at <  TIMESTAMPTZ '2026-12-14 00:00 America/New_York'
GROUP BY s.id, dc.name, i.first_name
ORDER BY s.starts_at;

-- Update: a substitute teacher for one session
UPDATE class_session
SET notes = 'Substitute teacher'
WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
  AND starts_at = TIMESTAMPTZ '2026-12-08 19:30 America/New_York';

-- Update: cancel a session (keeps its bookings; preferred over deleting)
UPDATE class_session
SET status = 'CANCELLED', notes = 'Studio closed'
WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
  AND starts_at = TIMESTAMPTZ '2026-12-08 19:30 America/New_York';

-- Delete (only works while nobody has booked it)
DELETE FROM class_session
WHERE notes = 'Holiday bachata workshop';
```

---

## student

A student of the studio.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `first_name` | VARCHAR(60) | yes | | |
| `last_name` | VARCHAR(60) | yes | | |
| `email` | VARCHAR(200) | yes | | Unique |
| `phone` | VARCHAR(30) | no | | |
| `date_of_birth` | DATE | no | | |
| `emergency_contact_name` | VARCHAR(120) | no | | |
| `emergency_contact_phone` | VARCHAR(30) | no | | |
| `waiver_signed_at` | TIMESTAMP WITH TIME ZONE | no | | When the liability waiver was signed |
| `marketing_opt_in` | BOOLEAN | yes | `false` | Agreed to receive newsletters |
| `notes` | VARCHAR(2000) | no | | Private notes, e.g. injuries to keep in mind |
| `created_at` | TIMESTAMP WITH TIME ZONE | yes | now | When the row was added |
| `privacy_accepted_at` | TIMESTAMP WITH TIME ZONE | no | | When they last ticked "I have read the privacy policy" when registering (V15) |
| `privacy_version` | VARCHAR(20) | no | | Which version of the policy, e.g. `2026-12-14` (`PrivacyPolicy.VERSION`) |
| `erased_at` | TIMESTAMP WITH TIME ZONE | no | | Set when an admin erased them (admin page, Privacy): name is "Erased student #id", email `erased-<id>@erased.invalid`, the other personal columns empty. Their bookings stay, with amounts |

```sql
-- Create
INSERT INTO student (first_name, last_name, email, phone,
                     emergency_contact_name, emergency_contact_phone, marketing_opt_in)
VALUES ('Ana', 'Lopez', 'ana@example.com', '407-555-0123',
        'Carlos Lopez', '407-555-0124', true);

-- Read: all students, newest first
SELECT id, first_name || ' ' || last_name AS student, email, phone,
       waiver_signed_at IS NOT NULL AS waiver_signed, created_at::date AS joined
FROM student
ORDER BY created_at DESC;

-- Read: one student's bookings
SELECT to_char(s.starts_at AT TIME ZONE 'America/New_York', 'Dy Mon DD  HH12:MI AM') AS starts,
       dc.name AS class, b.status
FROM booking b
JOIN class_session s ON s.id = b.session_id
JOIN dance_class dc ON dc.id = s.dance_class_id
WHERE b.student_id = (SELECT id FROM student WHERE email = 'ana@example.com')
ORDER BY s.starts_at DESC;

-- Read: students who haven't signed the waiver yet
SELECT first_name || ' ' || last_name AS student, email
FROM student
WHERE waiver_signed_at IS NULL
ORDER BY last_name;

-- Update: record the signed waiver
UPDATE student
SET waiver_signed_at = now()
WHERE email = 'ana@example.com';

-- Update: contact details
UPDATE student
SET phone = '407-555-0150', notes = 'Prefers evening classes'
WHERE email = 'ana@example.com';

-- Delete (only works while the student has no bookings or linked inquiries)
DELETE FROM student
WHERE email = 'ana@example.com';
```

---

## booking

A student's spot in a class session. Also holds the waitlist.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `session_id` | BIGINT | yes | | Points to `class_session.id` |
| `student_id` | BIGINT | yes | | Points to `student.id` |
| `status` | VARCHAR(20) | yes | `BOOKED` | `BOOKED`, `WAITLISTED`, `CANCELLED`, `ATTENDED` or `NO_SHOW` |
| `booked_at` | TIMESTAMP WITH TIME ZONE | yes | now | |
| `cancelled_at` | TIMESTAMP WITH TIME ZONE | no | | Filled in when cancelled |
| `checked_in_at` | TIMESTAMP WITH TIME ZONE | no | | Filled in when the student arrives |
| `price` | NUMERIC(8,2) | no | | What this date costs the student in US dollars, worked out when booked (see **Prices** below); kept so later price changes don't change past bookings. NULL = booked before migration V6, or the class had no price set |
| `payment_method` | VARCHAR(20) | no | | How the student will pay, chosen on the payment page: `IN_PERSON` or `ZELLE`. NULL = nothing to pay (only free first classes), or booked before migration V7 |
| `bundle_id` | UUID | yes | | Shared by the 4 bookings of one 4-class bundle (same registration; one class, or several classes with the same price and 4-class rate), so the admin page shows them on one line. NULL = not in a bundle, or booked before migration V10 |

A student can book the same session only once.

**Prices.** Each booked date is priced within one registration, in **bundles of 4**: dates of classes
with the same `price` **and** the same `price_4_classes` form a price group, in any combination of those
classes (e.g. 2 Bachata + 2 Salsa when both are $20 / $16); each full group of 4 dates of a price group
(in date order) is a bundle, and its dates cost `price_4_classes` each; dates left over (fewer than 4 in
their price group) cost `dance_class.price`. So 5 dates
= a bundle of 4 + 1 at the regular price, and 8 dates = 2 bundles. The student's first class of a class
is free (`0`, see below) and, on that first registration, does **not** count towards a bundle: a new
student's 4 dates = free + 3 at the regular price; 5 dates = free + a bundle of 4. A class without a 4-class rate has no
bundles; a missing `price` leaves the booking's price NULL. The confirmation dialog shows these prices
before booking (`POST /api/registrations/quote`, which books nothing). "Yes, register" then opens
`/payment.html`: the same two columns (classes on the left, cost on the right, each bundle with its
subtotal, the total at the bottom) and a choice of **In person** or **Pay through Zelle**. Completing it
books the dates with that `payment_method` (required unless there is nothing to pay) and opens
`/registration.html`, the summary. With Zelle the student scans the studio's QR code and must upload
an image of the receipt; it is **not stored in the database**, only emailed to the studio
(info@miva-life.com) with the registration. Every student also gets a confirmation email (see the
README, "Payment: in person or Zelle").

The website's **Register** button (on each class card) fills this table: the student picks one or more dates
in the calendar and gives their name and email. **Register Mixed Classes** (next to the "Classes" heading)
does the same with one calendar of every class, so one registration can book dates of several classes
(`GET /api/calendar`, `POST /api/registrations`); the free-first-class check below is done per class. The app finds or creates the `student` (matched by
email), creates the `class_session` for each date the first time someone books it, and adds a
`BOOKED` row per date. It books all the picked dates or none of them. It refuses the booking when the session is full (`BOOKED` + `ATTENDED` rows reach
`capacity`) or the session is `CANCELLED`, and only offers dates in months an admin has opened
(see [`registration_month`](#registration_month)).
To close a date (holiday, instructor away), set its `class_session` to `CANCELLED`; if nobody has
booked that date yet there is no row, so insert one with `status = 'CANCELLED'` (see `class_session` above).

**Free first class.** The first class of each dance class is free. Before booking, the app checks
whether the email (any letter case) already has a `booking` for any date of that class that isn't
`CANCELLED`. If so, the website tells the student their free class benefit for that class can no
longer be used, and books only if they choose to continue (as a paid class). A cancelled booking
doesn't use up the free class. To check one email by hand:

```sql
SELECT EXISTS (
    SELECT 1
    FROM booking b
    JOIN student s       ON s.id = b.student_id
    JOIN class_session c ON c.id = b.session_id
    JOIN dance_class d   ON d.id = c.dance_class_id
    WHERE lower(s.email) = lower('ana@example.com')
      AND d.slug = 'bachata'
      AND b.status <> 'CANCELLED'
) AS free_class_used;
```

### Who is booked

```sql
-- Upcoming registrations, soonest first
SELECT to_char(s.starts_at AT TIME ZONE 'America/New_York', 'Dy Mon DD HH12:MI AM') AS class_time,
       dc.name AS class, st.first_name || ' ' || st.last_name AS student, st.email, st.phone,
       to_char(b.booked_at AT TIME ZONE 'America/New_York', 'Mon DD HH12:MI AM') AS registered
FROM booking b
JOIN class_session s ON s.id = b.session_id
JOIN dance_class dc ON dc.id = s.dance_class_id
JOIN student st ON st.id = b.student_id
WHERE b.status = 'BOOKED' AND s.starts_at >= now()
ORDER BY s.starts_at, b.booked_at;
```

```sql
-- Create: book Ana into Tuesday's Bachata
INSERT INTO booking (session_id, student_id)
VALUES (
    (SELECT id FROM class_session
     WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
       AND starts_at = TIMESTAMPTZ '2026-12-08 19:30 America/New_York'),
    (SELECT id FROM student WHERE email = 'ana@example.com')
);

-- Read: the class list for one session (who's coming)
SELECT st.first_name || ' ' || st.last_name AS student, st.phone, b.status,
       to_char(b.booked_at AT TIME ZONE 'America/New_York', 'Mon DD HH12:MI AM') AS booked
FROM booking b
JOIN student st ON st.id = b.student_id
WHERE b.session_id = (SELECT id FROM class_session
                      WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
                        AND starts_at = TIMESTAMPTZ '2026-12-08 19:30 America/New_York')
ORDER BY b.status, b.booked_at;

-- Read: attendance per class over the last 30 days
SELECT dc.name AS class,
       count(*) FILTER (WHERE b.status = 'ATTENDED') AS attended,
       count(*) FILTER (WHERE b.status = 'NO_SHOW')  AS no_shows
FROM booking b
JOIN class_session s ON s.id = b.session_id
JOIN dance_class dc ON dc.id = s.dance_class_id
WHERE s.starts_at >= now() - INTERVAL '30 days'
GROUP BY dc.name
ORDER BY attended DESC;

-- Update: check the student in when they arrive
UPDATE booking
SET status = 'ATTENDED', checked_in_at = now()
WHERE student_id = (SELECT id FROM student WHERE email = 'ana@example.com')
  AND session_id = (SELECT id FROM class_session
                    WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
                      AND starts_at = TIMESTAMPTZ '2026-12-08 19:30 America/New_York');

-- Update: cancel a booking (keeps the record; preferred over deleting)
UPDATE booking
SET status = 'CANCELLED', cancelled_at = now()
WHERE student_id = (SELECT id FROM student WHERE email = 'ana@example.com')
  AND session_id = (SELECT id FROM class_session
                    WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
                      AND starts_at = TIMESTAMPTZ '2026-12-08 19:30 America/New_York');

-- Delete (for a booking made by mistake)
DELETE FROM booking
WHERE student_id = (SELECT id FROM student WHERE email = 'ana@example.com')
  AND session_id = (SELECT id FROM class_session
                    WHERE dance_class_id = (SELECT id FROM dance_class WHERE slug = 'bachata')
                      AND starts_at = TIMESTAMPTZ '2026-12-08 19:30 America/New_York');
```

---

## inquiry

Messages sent from the website's contact form. The app creates these rows; you mostly read them
and update their status.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `name` | VARCHAR(100) | yes | | |
| `email` | VARCHAR(200) | yes | | |
| `phone` | VARCHAR(30) | no | | |
| `interested_in` | VARCHAR(50) | no | | Class picked in the form, e.g. `Bachata` |
| `message` | VARCHAR(2000) | yes | | |
| `status` | VARCHAR(20) | yes | `NEW` | `NEW`, `CONTACTED`, `CONVERTED` or `CLOSED` |
| `student_id` | BIGINT | no | | Points to `student.id` once the person becomes a student |
| `created_at` | TIMESTAMP WITH TIME ZONE | yes | now | When the form was sent |
| `privacy_accepted_at` | TIMESTAMP WITH TIME ZONE | no | | When the sender ticked "I have read the privacy policy" (V15) |
| `privacy_version` | VARCHAR(20) | no | | Which version of the policy |

Messages are deleted automatically a year after they were sent (`PrivacyCleanup`, every night), and
when an admin erases the sender on the admin page's Privacy page.

```sql
-- Create (normally done by the website's contact form)
INSERT INTO inquiry (name, email, phone, interested_in, message)
VALUES ('Ana Lopez', 'ana@example.com', '407-555-0123', 'Bachata',
        'Is bachata OK for complete beginners?');

-- Read: new messages, newest first
SELECT id,
       to_char(created_at AT TIME ZONE 'America/New_York', 'Mon DD HH12:MI AM') AS received,
       name, email, phone, interested_in, message
FROM inquiry
WHERE status = 'NEW'
ORDER BY created_at DESC;

-- Read: how many messages per status
SELECT status, count(*) FROM inquiry GROUP BY status ORDER BY status;

-- Update: mark as contacted
UPDATE inquiry
SET status = 'CONTACTED'
WHERE email = 'ana@example.com' AND status = 'NEW';

-- Update: the person signed up; link the inquiry to their student record
UPDATE inquiry
SET status = 'CONVERTED',
    student_id = (SELECT id FROM student WHERE email = 'ana@example.com')
WHERE email = 'ana@example.com';

-- Delete: clean out closed messages older than a year
DELETE FROM inquiry
WHERE status = 'CLOSED' AND created_at < now() - INTERVAL '1 year';

-- Delete: one spam message (check its id with the first Read query)
DELETE FROM inquiry
WHERE id = 42 AND status = 'NEW';
```

---

## role, permission and role_permission

Who may do what once signed in. A role has the permissions granted to it in `role_permission`
**plus every permission of its parent role** (`parent_role_id`), the parent's parent, and so on.
The API checks permission codes, not role names, so a new role only needs a parent and its extra
permissions.

```
STUDENT                     classes.view, registrations.create
  └─ INSTRUCTOR (inherits)  + sessions.view_roster, sessions.check_in
       └─ ADMIN (inherits)  + classes.manage, schedules.manage, registration_months.manage, users.manage,
                              privacy.manage (V15: the admin page's Privacy page),
                              announcements.manage (V18: the admin page's Announcements page)
```

| Table.column | Type | Notes |
|---|---|---|
| `role.name` | VARCHAR(30) | Unique whatever the letter case: `STUDENT`, `INSTRUCTOR`, `ADMIN`, plus roles added on the admin page |
| `role.built_in` | BOOLEAN | `TRUE` for the three starting roles: the admin page can't change or delete them (V13) |
| `role.parent_role_id` | BIGINT | The role this one inherits from; NULL = none. Can't point to itself |
| `permission.code` | VARCHAR(60) | Unique, e.g. `classes.manage` |
| `role_permission` | (role_id, permission_id) | A permission given directly to a role |

The admin page needs `classes.manage` (classes), `schedules.manage` (weekly times) and
`registration_months.manage` (opening months). The others are defined for upcoming features.
A loop in the parent chain doesn't hang the app (it stops at the first repeat), but don't create one.

```sql
-- Every permission a role has, inherited ones included
WITH RECURSIVE chain AS (
    SELECT id, name, parent_role_id, 0 AS depth FROM role WHERE name = 'ADMIN'
    UNION ALL
    SELECT r.id, r.name, r.parent_role_id, c.depth + 1
    FROM role r JOIN chain c ON r.id = c.parent_role_id
    WHERE c.depth < 10
)
SELECT p.code, c.name AS granted_by
FROM chain c
JOIN role_permission rp ON rp.role_id = c.id
JOIN permission p ON p.id = rp.permission_id
ORDER BY c.depth, p.code;

-- Give instructors (and so admins) a new permission
INSERT INTO permission (code, description) VALUES ('reports.view', 'See attendance reports');
INSERT INTO role_permission (role_id, permission_id)
VALUES ((SELECT id FROM role WHERE name = 'INSTRUCTOR'), (SELECT id FROM permission WHERE code = 'reports.view'));
```

Roles can also be added and edited on the admin page's **Users** page (`/admin.html#users`). Changes
(there or in SQL) apply to signed-in users on their next request: the app reloads the user each time.

---

## users

People who can sign in. Named `users` because `user` is reserved in PostgreSQL. Emails are unique
whatever the letter case.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGINT | yes | automatic | Primary key |
| `email` | VARCHAR(200) | yes | | Sign-in name |
| `password_hash` | VARCHAR(200) | yes | | e.g. `{bcrypt}$2a$10$...`. Never the password itself |
| `first_name`, `last_name` | VARCHAR(60) | yes | | |
| `role_id` | BIGINT | yes | | Points to `role.id` |
| `student_id` | BIGINT | no | | The `student` this account belongs to, if any (one account each) |
| `instructor_id` | BIGINT | no | | The `instructor` this account belongs to, if any (one account each) |
| `user_type` | VARCHAR(20) | yes | `STAFF` | Who they are: `STAFF`, `INSTRUCTOR` (with `instructor_id`) or `STUDENT` (with `student_id`). The role decides permissions (V13) |
| `enabled` | BOOLEAN | yes | `TRUE` | `FALSE` = can't sign in |
| `created_at` | TIMESTAMP WITH TIME ZONE | yes | now | |
| `last_login_at` | TIMESTAMP WITH TIME ZONE | no | | Set at each sign-in |

The first admin is created by the app at startup from `MIVA_ADMIN_EMAIL` and `MIVA_ADMIN_PASSWORD`
(see the README, "Admin page"). Add, edit and delete the others on the admin page's **Users** page, or
with SQL:

```sql
-- Read: who can sign in
SELECT u.email, u.first_name, u.last_name, r.name AS role, u.enabled,
       to_char(u.last_login_at AT TIME ZONE 'America/New_York', 'Mon DD HH12:MI AM') AS last_sign_in
FROM users u JOIN role r ON r.id = u.role_id
ORDER BY r.name, u.email;

-- Change someone's role
UPDATE users SET role_id = (SELECT id FROM role WHERE name = 'ADMIN') WHERE lower(email) = lower('ana@example.com');

-- Stop someone signing in (takes effect at their next sign-in)
UPDATE users SET enabled = FALSE WHERE lower(email) = lower('ana@example.com');
```

To add a user by hand you need a password hash. Generate one on the server with
`htpasswd -bnBC 10 "" 'the-password' | tr -d ':\n'` and store it as
`'{bcrypt}' || '<that output>'`.

---

## password_reset_token

"Set your password" links emailed to users (migration V14): when an admin adds a user, or presses
**Reset Password** on the Users page. A link works once, for 15 minutes; a new link deletes the
user's older ones, and setting the password deletes them all. Deleting a user deletes their links,
and the nightly `PrivacyCleanup` deletes links a day after they expire.

| Column | Type | Required | Notes |
|---|---|---|---|
| `id` | BIGINT | yes | Primary key |
| `user_id` | BIGINT | yes | Points to `users.id` (`ON DELETE CASCADE`) |
| `token_hash` | CHAR(64) | yes | Unique. Hex SHA-256 of the token in the link; the token itself is only in the email |
| `expires_at` | TIMESTAMP WITH TIME ZONE | yes | 15 minutes after `created_at` |
| `used_at` | TIMESTAMP WITH TIME ZONE | no | When the password was set with it |
| `created_at` | TIMESTAMP WITH TIME ZONE | yes | |

---

## registration_month

Months open for student registration. Students only see and can book dates in a month listed here,
from today on. Admins open and close months on the admin page; closing a month stops new
registrations but keeps bookings already made. Migration V3 opened the month it ran in, so
registration kept working after that deploy.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `month` | DATE | yes | | Primary key; always the 1st, e.g. `2027-01-01` |
| `opened_at` | TIMESTAMP WITH TIME ZONE | yes | now | |
| `opened_by` | BIGINT | no | | Points to `users.id`; NULL when opened by a migration |

```sql
-- Read: open months from this month on
SELECT to_char(month, 'Month YYYY') AS month, opened_at, u.email AS opened_by
FROM registration_month m LEFT JOIN users u ON u.id = m.opened_by
WHERE month >= date_trunc('month', now() AT TIME ZONE 'America/New_York')::date
ORDER BY month;

-- Open / close January 2027 by hand
INSERT INTO registration_month (month) VALUES (DATE '2027-01-01') ON CONFLICT DO NOTHING;
DELETE FROM registration_month WHERE month = DATE '2027-01-01';
```

---

## announcement and announcement_image

The home page's **Announcements** carousel, above the Classes section (migration V18). Managed on the admin
page (`/admin.html#announcements`, needs `announcements.manage`, which ADMIN has). The website
(`GET /api/announcements`) shows the slides that are `active` and whose dates include today (studio time),
in `sort_order`; with none, the section is left out.

| Column | Type | Required | Default | Notes |
|---|---|---|---|---|
| `id` | BIGSERIAL | yes | | Primary key |
| `title` | VARCHAR(120) | yes | | The slide's heading |
| `body` | VARCHAR(5000) | no | | Formatted text under the title, as HTML from the admin page's editor (V19). The server keeps only `p`, `br`, `strong`/`b`, `em`/`i`, `u`, `s`, `h2`, `h3`, `ul`, `ol`, `li`, `blockquote`, `hr`, `a href` (website pages, `http(s)://`, `mailto:`), and `style` limited to the palette's text colors (`span`), highlights (`mark`) and left/center/right alignment (`p`, `h2`, `h3`) before saving (`RichText`), so the website can show it as HTML. NULL = none |
| `title_es`, `body_es` | VARCHAR | no | | Spanish text for the website's Spanish page; NULL = the English is shown |
| `link_label`, `link_url` | VARCHAR(40), VARCHAR(500) | no | | Optional button: both or neither (checked). The URL is a page of the website (`/#classes`) or `http(s)://…`; anything else (e.g. `javascript:`) is refused |
| `link_label_es` | VARCHAR(40) | no | | The button's Spanish text; NULL = the English |
| `starts_on`, `ends_on` | DATE | no | | First and last day shown, both included, studio time; NULL = no limit. `ends_on` can't be before `starts_on` (checked) |
| `active` | BOOLEAN | yes | `true` | `false` = hidden from the website, kept for later |
| `sort_order` | INTEGER | yes | `0` | Order in the carousel, lowest first (the admin page's ↑ ↓ buttons) |
| `image_updated_at` | TIMESTAMP WITH TIME ZONE | no | | When the image was last uploaded; NULL = none. Part of its address (`/api/announcements/3/image?v=…`) |
| `created_at` | TIMESTAMP WITH TIME ZONE | yes | now | When the row was added |

`announcement_image` works like [`class_image`](#class_image): `announcement_id` (primary key, deleted with the
slide), `content_type` (`image/jpeg`, `image/png` or `image/webp`, checked from the bytes) and `data` (at most 5 MB).

```sql
-- What the website shows today, in order
SELECT id, title, starts_on, ends_on FROM announcement
WHERE active AND (starts_on IS NULL OR starts_on <= current_date) AND (ends_on IS NULL OR ends_on >= current_date)
ORDER BY sort_order, id;
```

---

## Rules the database enforces

- A student can book the same session only once.
- Statuses only accept their listed values.
- A session must end after it starts; a slot's end date can't be before its start date.
- `day_of_week` must be 1 to 7; durations and capacities must be greater than 0.
- Student emails are unique; instructor emails are unique when filled in.
- Every reference must point to an existing row (no booking for a missing session, and so on).
- User emails are unique whatever the letter case; a student or instructor has at most one account.
- A role can't be its own parent; a `registration_month` must be the 1st of a month.

## Changing the database later

Never edit a migration that has already run (Flyway checks them and refuses to start).
Add a new file with the next number instead, for example
`V3__add_room_to_class_session.sql`, plus the matching field in the entity.

The sample classes and times are in `V2__seed_classes.sql`. You can still edit that file
before the first deploy; after it has run, put changes in a new migration.

```bash
# Which migrations have run
sudo -u postgres psql miva -c "SELECT version, description, installed_on, success FROM flyway_schema_history ORDER BY installed_rank;"
```
