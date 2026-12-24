# MIVA LIFE — website

React + TypeScript (Vite) frontend and Spring Boot 4 backend for the MIVA LIFE dance and fitness studio.
It deploys to the home Ubuntu server described in
"Home Workstation Hosting Setup — React + Spring Boot".

```
miva/
├── frontend/                 React 19 + TypeScript + Vite → frontend/dist, served by Nginx
│   ├── tsconfig.json         strict TypeScript settings
│   ├── vite.config.ts        dev proxy: /api → localhost:8080
│   └── src/
│       ├── types.ts          API data types (mirror the Java records)
│       ├── api.ts            typed fetch helpers: getClasses(), sendInquiry()
│       ├── App.tsx
│       ├── index.css         brand theme (dark olive, olive, black, beige, gray)
│       └── components/       Header, Hero, ClassList, ClassCard, ContactForm, Location, Footer
├── backend/                  Spring Boot 4.1 + Java 25 → backend/target/app.jar, run by systemd
│   ├── src/main/java/com/miva/
│   │   ├── classes/          GET  /api/classes, GET /api/classes/{id} (read from the database)
│   │   ├── inquiries/        POST /api/inquiries (contact form, saved in the database, emailed to you)
│   │   └── domain/           JPA entities + repositories, one per table
│   └── src/main/resources/db/migration/   Flyway SQL migrations (V1 tables, V2 sample classes)
├── docs/database.md          table diagram, rules, how to change the database
└── deploy.sh                 build + copy to the server + restart
```

## Design

| Section | Background | Notes |
|---|---|---|
| Header + hero | Beige `#F6F1E8` | Barre photo on the right, fading into the beige |
| Classes | Dark olive `#252A16` | Beige cards, olive `#78831E` accents |
| "Try your first class" | Beige | White form fields, dark olive button |
| Footer | Dark olive | Beige text, olive top line |

Black `#1A1A1A` is used for body text and gray `#808080` for borders. All colors are
defined once at the top of `frontend/src/index.css`.

**Hero photo:** `frontend/public/hero-barre.jpg`. To change it, add the new file to
`frontend/public` and update `HERO_IMAGE` at the top of `frontend/src/components/Hero.tsx`.
Make sure you have the rights to use any photo on the business website.

**Studio address and map buttons:** edit the `STUDIO` values at the top of
`frontend/src/components/Location.tsx`. The "Open in Apple Maps" and "Open in Google Maps"
buttons are built from them automatically (no API key needed).

## Keeping frontend and backend in sync

The API's data shapes are defined twice, once per language:

| Java record (backend) | TypeScript type (`frontend/src/types.ts`) |
|---|---|
| `classes/DanceClass.java` | `DanceClass` |
| `classes/ClassSlot.java` | `ClassSlot` |
| `registrations/ScheduledClass.java`, `StudentClasses.java` | `ScheduledClass`, `StudentClasses` |
| `registrations/RescheduleLookup.java`, `RescheduleRequest.java`, `RescheduleResult.java` | `RescheduleLookup`, `RescheduleRequest`, `RescheduleResult` |
| `inquiries/Inquiry.java` | `Inquiry` |
| `inquiries/InquiryResponse.java` | `InquiryResponse` |

When you add or rename a field in a record, make the same change in `types.ts`.
`npm run typecheck` then shows every place in the React code that needs updating.

## What you need on your laptop

- **Java 25** (e.g. Temurin 25): `java -version`
- **Maven 3.9+**, only once, to create the Maven wrapper (below)
- **Node.js 22 or 24 LTS**: `node -v`
- Git
- Editor: VS Code or IntelliJ IDEA both understand TypeScript and Spring Boot

## First-time setup

```bash
# 1. Create the Maven wrapper (mvnw) once; commit the files it creates
cd backend
mvn -N wrapper:wrapper
cd ..

# 2. Install frontend packages (creates package-lock.json; commit it)
cd frontend
npm install
cd ..

# 3. Make the deploy script executable
chmod +x deploy.sh
```

## Local database

The tests don't need this: they start their own throwaway PostgreSQL (see
`backend/src/test/java/com/miva/TestDatabase.java`), so `./deploy.sh` works without any local
database. Only `./mvnw spring-boot:run` needs PostgreSQL on your laptop (the server has its own, from Step 3
of the hosting guide). One-time setup on a Mac:

```bash
brew install postgresql@17
brew services start postgresql@17
psql postgres -c "CREATE USER miva WITH PASSWORD 'miva';"
psql postgres -c "CREATE DATABASE miva OWNER miva;"
```

That matches the defaults in `backend/src/main/resources/application.properties`. You don't
create any tables: Flyway creates them the first time the app or the tests start. Tables,
diagram and rules: [docs/database.md](docs/database.md).

## Run it locally

Two terminals:

```bash
# Terminal 1: API on http://localhost:8080
cd backend
./mvnw spring-boot:run
```

```bash
# Terminal 2: website on http://localhost:5173 (calls to /api go to port 8080)
cd frontend
npm run dev
```

Useful frontend commands:

| Command | What it does |
|---|---|
| `npm run dev` | Dev server with instant reload |
| `npm run typecheck` | Checks all TypeScript types, no output files |
| `npm run build` | Type-checks, then builds `frontend/dist` (fails on any type error) |
| `npm run preview` | Serves the built `dist` folder locally |

Quick API checks:

```bash
curl http://localhost:8080/api/classes
curl http://localhost:8080/actuator/health
curl -X POST http://localhost:8080/api/inquiries \
  -H "Content-Type: application/json" \
  -d '{"name":"Ana","email":"ana@example.com","phone":"","interestedIn":"Bachata","message":"Is bachata OK for beginners?"}'
```

## Deploy to the home server

After Steps 1–6 of the hosting guide are done:

```bash
./deploy.sh
```

The script stops before uploading anything if the TypeScript check or the Java tests fail.

## Admin page

Staff sign in at **`/admin.html`** (locally: http://localhost:5173/admin.html) to:

- add classes, edit them, or hide them from the website;
- give each class a photo for its card on the website (**Add photo** / **Change photo** / **Remove photo**,
  `classes.manage`). The page shrinks the photo (at most 1600 px, JPEG) before sending it, so a phone
  photo is fine; JPEG, PNG and WEBP are accepted (HEIC only from Safari, which can convert it), at most
  5 MB. The card shows it cropped to 3:2, so a landscape photo works best. Photos are kept in the
  database (table `class_image`), so they are in its backups and need no extra folder on the server;
- delete a class for good (**Delete**, `classes.manage`). A confirmation shows how many students
  registered and how many paid. Deleting removes the class, its weekly times, its dates and **every
  booking for it, paid ones included**; it can't be undone. Students themselves stay. To take a class off
  the website but keep its history, use **Hide**;
- manage class categories on **Categories** (`/admin.html#categories`, `classes.manage`): the groups the
  website filters classes by. Add one (name, optional web id, order), rename or reorder it, or delete it.
  A category that still has classes can't be deleted: the page lists them, so move them to another
  category (Edit on the class) or delete them first. The web id can't change once created;
- manage the home page's **Announcements** (`/admin.html#announcements`, `announcements.manage`, which ADMIN
  has): the carousel above the Classes section. Each slide has a title and formatted text (two heading sizes, bold, italic, underline, strikethrough,
  the site's text colors and highlights, left/center/right alignment, lists, quotes, divider lines, links;
  the editor previews it like the slide; English, optional Spanish; the server keeps only those safe tags
  and palette colors),
  an optional image (shrunk like class photos), an optional button (text + a page of the website such as
  `/#classes`, or a full `https://` address) and optional first/last days, so it appears and disappears by
  itself. Hide a slide to keep it for later; ↑ ↓ set the order. With no slide showing, the section is left
  out of the home page. The carousel plays by itself (not for visitors who prefer reduced motion), pauses
  on hover or focus, and has a pause button, arrows, dots and swipe;
- add and remove each class's weekly times (day, time, instructor, spots, start/end dates);
- open months for student registration. Students can only book dates in an open month, from today
  on. Closing a month stops new registrations; bookings already made stay;
- **admins only:** see every registered student on **Registered students** (`/admin.html#students`):
  contact details, how they pay (in person, still to pay at the studio, or Zelle, paid), how many
  classes, the total, and each date they booked. Filter by payment and search by name, email, phone or
  class. Needs the `registrations.view` permission, which only the ADMIN role has.
  Under **Show classes**, each booked class has its own **Paid** and **Not paid** checkboxes
  (`payments.verify`, ADMIN only). After a confirmation, Paid emails the student that the studio verified
  the payment for that class; Not paid emails them that it couldn't be verified and they need to pay (at
  the studio or through Zelle). Unticking goes back to "not checked" without an email. The student's row
  sums it up in **Payment check** (e.g. "2 paid · 1 not checked"). Saved per booking in
  `booking.payment_status`. Classes bought as a 4-class bundle are one line ("4-class bundle", its 4
  dates and the bundle's total; a bundle can mix classes with the same prices, e.g. "Bachata + Salsa") with one Paid / Not paid for all of them, and one email. The server
  enforces it: marking any class of a bundle marks all its classes (not cancelled ones) and sends one email. Bookings
  share `booking.bundle_id` when they're in the same bundle; bookings made before this existed show one
  line per date.
  **Delete** (`registrations.delete`, ADMIN only, migration V11), after a confirmation, with no email to the
  student: on a class line it deletes that registration (a bundle line deletes all its classes, the
  server enforces it) and frees the spot; a student left with no classes drops off the list but their
  record stays. On the student's row it deletes the student (name, email, phone) and every registration of
  theirs; contact-form messages and a sign-in account linked to them stay, unlinked.
- **admins only:** manage who can sign in on **Users** (`/admin.html#users`, `users.manage`, migration V13):
  - **Users**: add a user (name, email, type, role), edit them (an empty password keeps the old one;
    untick **Can sign in** to stop them for a while) or delete them.
  - **Set your password email** (migration V14): a new user gets an email with a link to
    `/reset-password.html`, where they choose their own password (12 to 72 characters). The link works
    **once, for 15 minutes**; a newer link cancels older ones. If it expires, press **Reset Password**
    on their row (also for anyone who forgot theirs: it emails a reset link; their current password
    keeps working until they use it). The admin may still type a password when adding someone (optional; required only when
    email isn't set up). Only a SHA-256 fingerprint of each link is stored (`password_reset_token`), and
    the link is never logged. Needs the SMTP settings (see "Email when someone sends the contact form")
    The link points to **https://miva-life.com** in production and to **http://localhost:5173** on your
    laptop: `./mvnw spring-boot:run` turns on the `dev` profile (`pom.xml`), which reads
    `application-dev.properties`; the server runs `app.jar` without it. `MIVA_SITE_URL` overrides both.
    The **type** says who they are: *Staff*; *Instructor*, linked to an instructor record (pick one or
    make a new one from the name and email); *Student*, linked to the registered student with the same
    email (made if missing). Deleting a user keeps their student or instructor record.
  - **Roles**: the built-in ADMIN, INSTRUCTOR and STUDENT are shown but can't change. **Add role** makes
    your own (e.g. "Front desk"): tick its permissions and, optionally, a role whose permissions it
    also gets. A role can be deleted once no user has it and no role inherits from it.
  - Safety: you can't delete or disable yourself, or make a change that takes away your own
    `users.manage`, so an admin always remains. Changes apply to signed-in people on their next click
    (a deleted or disabled user is signed out). Logged: `journalctl -u miva | grep USERS`.
  - API: `com.miva.admin.UserAdminController` (`/api/admin/users`, `/api/admin/roles`,
    `/api/admin/user-options`).

The page only talks to the admin API under `/api/admin/**` (`com.miva.admin.AdminController`).
Every call needs a signed-in user whose role grants the right permission. Roles inherit: ADMIN gets
everything INSTRUCTOR has, which gets everything STUDENT has (tables `role`, `permission`,
`role_permission`, `users`; see [docs/database.md](docs/database.md#role-permission-and-role_permission)).

**First admin account.** Add these lines to `/etc/miva/miva.env` and run `sudo systemctl restart miva`:

```bash
MIVA_ADMIN_EMAIL=you@example.com
# At least 12 characters
MIVA_ADMIN_PASSWORD=a-long-password
# The site is served over HTTPS: only send the sign-in cookie over HTTPS
SERVER_SERVLET_SESSION_COOKIE_SECURE=true
```

On startup the app creates that ADMIN user if no user has that email (`journalctl -u miva | grep ADMIN`).
It never changes an existing account, so changing the password here later does nothing. You can
remove the password line after the first start.

Locally, put the same two lines in `backend/local.env` (ignored by git), which the app reads by itself:

```bash
cd backend
cp local.env.example local.env   # then edit the email and password
./mvnw spring-boot:run           # log: "Created ADMIN account <you@example.com>"
```

How sign-in works: `POST /api/auth/login` starts a session kept in an HTTP-only, same-site cookie
(8 idle hours). Changes also need a CSRF token, which the server sets in the `XSRF-TOKEN` cookie and
the page sends back in the `X-XSRF-TOKEN` header. Admin actions are logged
(`journalctl -u miva | grep -E "ADMIN|SIGN-IN"`).

## Payment: in person or Zelle

After picking classes, students choose **In person** or **Pay through Zelle** on `/payment.html`;
the choice is saved on each booking (`booking.payment_method`). With Zelle they scan the studio's QR
code (`frontend/public/MIVA_ZELLE_QR.png`; replace the file to change it), pay, and must upload an
image of the receipt before completing.

**The receipt is never saved.** It is sent with the registration and only emailed to the studio:

- **To the studio** (`info@miva-life.com`), when a student pays through Zelle: who paid, the classes and
  cost, and the receipt image attached. Reply goes to the student.
- **To the studio** (`info@miva-life.com`), when a student chooses to pay in person: who registered,
  everything they picked (classes, dates, bundles, prices) and the amount to collect at the studio.
- **To the studio** (`info@miva-life.com`), when someone registers for the first time (an email address
  never registered before), whatever they pay, free first class included: "New student", with their
  name, email, phone, how they pay and what they booked. Reply goes to the student. The website's reply
  never says whether an email is new.
- **To the student**, for every registration: a confirmation with the same information as the summary
  page (classes, cost with bundles, total, and how they pay).

Every email the app sends ends with the **Cancellation & Rescheduling Policy**; its wording lives in one
place, `backend/src/main/java/com/miva/mail/CancellationPolicy.java`.

Both use the SMTP settings of the contact-form email below (`SPRING_MAIL_HOST` ...); without them no
email is sent, and the logs say so. To send the studio email elsewhere, set
`MIVA_PAYMENT_NOTIFY_TO=other@example.com` (comma-separate for several).

Locally, put the email settings in `backend/local.env` using Spring's names, `spring.mail.host=...`
(see `backend/local.env.example`): inside that file `SPRING_MAIL_HOST` style names are ignored, they
only work as real environment variables like on the server. Tests never send email, whatever
`local.env` says.

**Nginx:** receipts can be up to 5 MB, but Nginx refuses requests over 1 MB by default. In the site's
`location /api/` block add:

```nginx
client_max_body_size 6m;
```

and run `sudo nginx -t && sudo systemctl reload nginx`. Without it, Zelle registrations with a large
photo fail with "Request failed (413)".

## Reschedule Classes

Next to **Register Classes**, students press **Reschedule Classes**, enter the email they registered
with or their first and last name, and see their upcoming classes, each with an **Edit** button. Edit opens
that class's calendar; picking a date and time moves the booking there (same price, payment and bundle), and
the student and the studio get an email.

- A class can only be moved to a date up to **30 days after the student registered for it**.
- A class can't be changed **less than 1 hour before it starts** (Edit shows the error instead of the calendar).
- Several students with the same name: they're asked for their email instead.
- API: `POST /api/reschedule/lookup` and `POST /api/reschedule` (`com.miva.registrations.RescheduleController`);
  every move is logged (`journalctl -u miva | grep RESCHEDULED`).

There is no password or code: anyone who knows a student's email or full name can see their upcoming
class dates (nothing else) and move them. See "Next ideas" for an emailed code.

## English / Spanish

The main page has an **EN | ES** switch in the header. Choosing ES changes the whole page to Spanish:
the menu, hero, class cards, calendars, the register, confirm and reschedule windows, the contact form,
the footer, dates ("martes, 8 de diciembre") and the server's messages. The choice is remembered on that
device.

- The website's own words are in `frontend/src/i18n.tsx` (EN and ES side by side; TypeScript checks
  that both have every key).
- Class names, descriptions, levels and category names come from the database. Their Spanish text is
  set in the admin page: **Spanish** fields in the class form, **Name in Spanish** in the category form.
  Empty = the English text is shown. Migration V12 adds these columns and fills Spanish text for the
  starting classes and categories (only where their English text wasn't changed).
- The frontend asks for Spanish with the `X-Miva-Lang: es` header (`com.miva.i18n.Lang`); without it,
  everything is English, whatever the browser's language.
- The payment page (payment.html) and the registration summary (registration.html) follow the same
  choice and have the switch too.
- The privacy policy (privacy.html) is in both languages too.
- Still English: the FAQ page, the admin page and all emails.

## Privacy (GDPR)

- **Privacy policy:** `privacy.html` (English and Spanish), linked in every page's footer and from both
  forms. Its text is in `frontend/src/privacy/PrivacyPage.tsx`. **Have a lawyer review it before going
  live**: it describes what the code does, but whether it fits your business is a legal question.
- **Consent:** the Register form and the contact form have a required "I have read the privacy policy"
  box. The server refuses either form without it (400) and saves when it was ticked and which version
  (`student.privacy_accepted_at` / `privacy_version`, same on `inquiry`). The version is
  `PrivacyPolicy.VERSION` in the backend: when the policy changes in a way that matters, change it and the
  "Last updated" date in `PrivacyPage.tsx` together.
- **Requests from a person** (admin page → **Privacy**, needs `privacy.manage`, which ADMIN has): look
  them up by email to see everything stored about them.
  - **Download data (JSON)** gives the file to send them (right of access).
  - **Erase this person** forgets them (right to erasure). Their contact messages and sign-in account
    are deleted, and their upcoming classes are cancelled without an email. Their student record
    becomes "Erased student #12": the bookings stay with their amounts and payment status, because
    the accounts must still add up, but no longer say who paid. You can't erase your own account.
  - The policy promises an answer within one month.
- **Retention:** every night at 3:30 AM a job (`PrivacyCleanup`) deletes contact messages older than a
  year (`miva.privacy.message-retention-days`, default 365; the policy says one year, so change both) and
  password links a day after they expire. Student records are kept until someone asks to be erased.
- **Logs:** students' and visitors' emails are mostly hidden (`a***@example.com`) and their names left
  out; the record id (`student #12`, `INQUIRY #7`) finds them in the database. Staff emails in admin
  activity lines stay whole, so it's clear who did what.
- **No third parties:** the fonts (Fraunces, Inter) come from npm (`@fontsource/*`) and are served by
  the website, so visitors' browsers never contact Google. The site sets no cookies for visitors; staff
  get the sign-in and CSRF cookies. Keep it that way, or update the policy's cookie section.
- Not covered: Zelle receipts sit in the studio's mailbox (the website never stores them), and the
  server's own Nginx access logs (IP addresses) follow its log rotation. The policy mentions both in
  general terms.

## Email when someone sends the contact form

Each contact-form message is saved first and then emailed to you in the background. The email's
Reply-To is the person who wrote, so pressing Reply answers them. If sending fails the message is
still saved, and the error is in the log (`journalctl -u miva | grep INQUIRY`).

It is off until you add these lines to `/etc/miva/miva.env` on the server and run
`sudo systemctl restart miva`:

```bash
# Who gets the email (comma-separate for several)
MIVA_NOTIFY_TO=you@example.com
# Sender; most providers require your own address
MIVA_NOTIFY_FROM=you@example.com
# Your email provider's SMTP server
SPRING_MAIL_HOST=smtp.gmail.com
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=you@example.com
# Gmail: an app password, not your normal password
SPRING_MAIL_PASSWORD=your-app-password
```

Keep each comment on its own line. systemd reads everything after `=` as the value, so a
comment at the end of a line becomes part of it, and a bad `SPRING_MAIL_PORT` stops the app
from starting.

The Gmail values are an example: Gmail needs 2-step verification turned on to create an app
password (Google Account > Security > App passwords). Other providers list their SMTP host and
port in their help pages. Times in the email use `America/New_York`; change
`miva.notify.time-zone` in `application.properties` if needed.

Contact-form messages are saved in the `inquiry` table. To read new ones on the server:

```bash
sudo -u postgres psql miva -c "SELECT created_at, name, email, interested_in, message FROM inquiry WHERE status = 'NEW' ORDER BY created_at DESC;"
```

## Before going live

- [ ] Create the first admin (see "Admin page"), then replace the **sample classes and times** from
      `V2__seed_classes.sql` on the admin page, and open the months students can register for.
- [ ] Check the hero text in `frontend/src/components/Hero.tsx`.
- [ ] Turn on the inquiry email: add the `MIVA_NOTIFY_*` and `SPRING_MAIL_*` lines to
      `/etc/miva/miva.env` (see "Email when someone sends the contact form").
- [ ] Have the privacy policy (`frontend/src/privacy/PrivacyPage.tsx`) reviewed, and name your hosting
      and email providers in it if your lawyer wants them listed (see "Privacy (GDPR)").

## Next ideas

- Reschedule Classes: email the student a one-time code before showing or moving their classes, and
  limit repeated lookups.

- Email the studio (and the student) when someone registers for a class.
- Admin page: manage users and roles, instructors, students and bookings; class rosters for instructors.
- Limit repeated failed sign-ins (no lockout or rate limit yet).
- Memberships, class packs and payments.
- Instructor bios and photos, pricing, a class-pass purchase flow.
- Admin page to edit the schedule.
- Generate `types.ts` automatically from the backend (OpenAPI) once the API grows.
