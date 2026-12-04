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
- add and remove each class's weekly times (day, time, instructor, spots, start/end dates);
- open months for student registration. Students can only book dates in an open month, from today
  on. Closing a month stops new registrations; bookings already made stay.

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
remove the password line after the first start. Locally, start the API with the same variables:
`MIVA_ADMIN_EMAIL=you@example.com MIVA_ADMIN_PASSWORD=a-long-password ./mvnw spring-boot:run`.

How sign-in works: `POST /api/auth/login` starts a session kept in an HTTP-only, same-site cookie
(8 idle hours). Changes also need a CSRF token, which the server sets in the `XSRF-TOKEN` cookie and
the page sends back in the `X-XSRF-TOKEN` header. Admin actions are logged
(`journalctl -u miva | grep -E "ADMIN|SIGN-IN"`).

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

## Next ideas

- Email the studio (and the student) when someone registers for a class.
- Admin page: manage users and roles, instructors, students and bookings; class rosters for instructors.
- Limit repeated failed sign-ins (no lockout or rate limit yet).
- Memberships, class packs and payments.
- Instructor bios and photos, pricing, a class-pass purchase flow.
- Admin page to edit the schedule.
- Generate `types.ts` automatically from the backend (OpenAPI) once the API grows.
