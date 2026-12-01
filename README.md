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
│       └── components/       Header, Hero, ClassList, ClassCard, ContactForm, Footer
├── backend/                  Spring Boot 4.1 + Java 25 → backend/target/app.jar, run by systemd
│   └── src/main/java/com/miva/
│       ├── classes/          GET  /api/classes, GET /api/classes/{id}
│       └── inquiries/        POST /api/inquiries (contact form)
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

Contact-form messages land in the server log:

```bash
journalctl -u miva | grep INQUIRY
```

## Before going live

- [ ] Replace the **sample schedule** in `backend/src/main/java/com/miva/classes/ClassCatalog.java`
      (descriptions, levels, durations and times are placeholders).
- [ ] Check the hero text in `frontend/src/components/Hero.tsx`.
- [ ] Decide where inquiries should go next: database (PostgreSQL) and/or an email notification.

## Next ideas

- Move classes and inquiries into PostgreSQL (Spring Data JPA).
- Instructor bios and photos, pricing, a class-pass purchase flow.
- Admin page to edit the schedule.
- Generate `types.ts` automatically from the backend (OpenAPI) once the API grows.
