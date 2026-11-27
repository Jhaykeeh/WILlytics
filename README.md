# WILlytics KPI System

WILlytics is a web application for defining, monitoring, reviewing, and reporting Key Performance Indicators (KPIs). It gives administrators a controlled way to set KPI targets and schedules, gives KPI owners a workspace for submitting periodic progress check-ins, and gives leadership a read-only view of organizational performance.

The interface follows the WILlytics brand: forest green for primary navigation and actions, emerald for verified progress, gold for highlights and warnings, and a clean enterprise dashboard layout with `Monitor · Analyze · Improve` as the guiding message.

The system is designed around a cycle-based workflow: KPIs belong to a cycle and category, have owners and check-in schedules, and are evaluated against expected progress. Submitted check-ins are reviewed before they become part of the official monitoring and reporting view.

## What the system does

### 1. User and access management
- Authenticates users with a secure JWT session cookie.
- Enforces three roles: `ADMINISTRATOR`, `KPI_OWNER`, and `LEADERSHIP`.
- Lets administrators create, search, edit, activate, and deactivate users.
- Blocks unsafe changes such as self-demotion and removing the last active administrator.
- Supports forced password changes, logout, inactive accounts, lockouts, and failed-attempt tracking.

### 2. KPI planning and setup
- Lets administrators create and update KPIs with cycle, category, name, description, type, target, weight, unit, frequency, and owners.
- Enforces that total KPI weight within a cycle does not exceed 100.
- Supports milestones and scheduled check-in dates.
- Lets administrators archive KPIs or roll them over into a new cycle with shifted milestones and schedules.
- Provides reference data for cycles, categories, and root-cause tags.

### 3. Check-ins and evidence
- Lets KPI owners see only the KPIs assigned to them.
- Shows owners their upcoming and past check-in schedules.
- Lets owners submit current value, notes, evidence reference, completed milestones, and root cause.
- Requires a root cause when the reported progress is too far behind expected progress.
- Allows resubmission by superseding an earlier check-in.
- Records evidence as a type/reference/original filename rather than uploading a binary file in the current UI.

### 4. Review, monitoring, and alerts
- Gives administrators a review queue for submitted check-ins.
- Lets administrators verify or return a check-in with remarks.
- Notifies the owner when a check-in is reviewed.
- Computes expected progress from cycle dates and actual progress from verified check-ins.
- Marks each KPI as `ON_TRACK`, `AT_RISK`, `OFF_TRACK`, or `NO_DATA`.
- Flags overdue, missed, and no-data check-ins.
- Lets administrators configure alert thresholds, reminder lead time, reminder interval, and maximum alert frequency.
- Generates notifications for submissions, reviews, and status issues, with deduplication based on alert rules.

### 5. Dashboard and reports
- Shows active KPI counts, weighted achievement, status counts, overdue check-ins, and category breakdown.
- Shows recent check-ins relevant to the logged-in user.
- Supports role-scoped report preview and CSV export.
- Exports include a UTF-8 BOM and escape spreadsheet formula characters.

### 6. Analytics, recommendations, and action plans
- Shows live performance trends, category comparisons, and the largest verified progress gaps.
- Generates recommendations from monitoring status, expected pace, overdue flags, missed schedules, and alert rules.
- Clearly separates system-generated suggestions from administrator-approved action plans.
- Requires administrator review before a recommendation becomes an action plan; no recommendation is executed automatically.
- Persists action plans with owner details, priority, issue, supporting data, suggested action, expected outcome, timeline, and status.
- Provides a settings workspace for account details, password change, alert rules, and notification summaries.

## Role capabilities

| Role | What the role can do |
|---|---|
| **Administrator** | Full system control: manage users, create/edit/archive/roll over KPIs, review check-ins, monitor all KPIs, configure alerts, approve recommendations, update action plans, and export reports. |
| **KPI Owner** | View assigned KPIs and schedules, submit check-ins with evidence and root cause, view own check-ins, receive notifications, and view dashboard, monitoring, analytics, recommendations and reports scoped to assigned KPIs. |
| **Leadership** | Read-only oversight: view dashboard, monitoring, analytics, recommendations, action plans, reports, alert rules, and notifications. Cannot edit KPIs, manage users, review check-ins, approve recommendations, or change alert rules. |

Access is enforced in both the UI and API. The frontend redirects users away from pages their role cannot open. The backend authenticates every `/api/v1/**` request and applies admin-only checks and owner-based data filtering.

## KPI lifecycle

1. Administrator creates a cycle, category-backed KPI, owner assignments, milestones, and check-in schedule.
2. Owner sees the assigned KPI and submits a check-in on or before the due date.
3. Administrator reviews the submission and verifies or returns it with remarks.
4. System evaluates progress against expected pace using the configured alert rules.
5. Status, overdue flags, and notifications appear in monitoring, dashboard, alerts, analytics, and reports.
6. Recommendations are generated from the live monitoring view; an administrator reviews and approves one only if intervention is needed.
7. Approved recommendations become action plans with accountable details, priority, timeline, and status tracking.
8. At the end of a cycle, the administrator archives the KPI or rolls it over into a new cycle.

## Technology stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1.2, Spring Security, OAuth2 Resource Server, Spring Data JPA, Flyway |
| Database | PostgreSQL |
| Frontend | React 19, Vite 8, React Router, Recharts, Lucide React, Tailwind CSS 4 |
| Validation/API | Jakarta Validation, Jackson, BCrypt password hashing |
| Testing/Build | Maven Wrapper, JUnit, Mockito, Oxlint, Vite build |

## Repository structure

```text
docs/
  SRS.docx.pdf
  SDD.docx.pdf

kpi-backend/
  src/main/java/com/wil/kpi_backend/
    auth/        Login, JWT, password change, session helpers
    config/      Security, CORS, application configuration
    system/      KPIs, check-ins, reviews, monitoring, alerts, dashboard, reports
    user/        User management
  src/main/resources/db/migration/
    V1__init.sql
    V2__seed.sql
    V3__seed_cycles.sql

wil-kpi-frontend/
  src/api/       API clients and fetch wrapper
  src/auth/      Login session and route protection
  src/components/ Shared layout and UI components
  src/pages/     User management, KPI builder, check-ins, review, monitoring, alerts, dashboard, reports
```

## Running locally for testing

### Prerequisites

- JDK 21
- Node.js 20+ and npm
- PostgreSQL database access, or Supabase credentials
- A JWT secret of at least 32 bytes
- Git access to this repository

### Option A: each tester runs the full stack locally

This is the safest option for testing because every tester gets an isolated app and database session.

1. Configure the backend by creating this git-ignored file:

   ```text
   kpi-backend/src/main/resources/application-local.properties
   ```

   Use this template with your own values:

   ```properties
   spring.datasource.url=jdbc:postgresql://<host>:<port>/<database>?sslmode=require
   spring.datasource.username=<db-user>
   spring.datasource.password=<db-password>
   app.auth.jwt-secret=<random-secret-at-least-32-bytes>
   app.auth.cookie-secure=false
   app.auth.cookie-same-site=Lax
   app.cors.allowed-origins=http://localhost:5173
   ```

   Never commit this file. `.env`, `.env.*`, and `application-local.properties` are ignored by Git.

2. Start the backend:

   ```powershell
   cd kpi-backend
   .\mvnw.cmd spring-boot:run
   ```

   Health check: `http://localhost:8080/actuator/health`

3. In another terminal, start the frontend:

   ```powershell
   cd wil-kpi-frontend
   npm install
   npm run dev
   ```

4. Open `http://localhost:5173` and log in with an account created by the administrator.

### Option B: testers run only the frontend against one shared backend

Use this only if the shared backend is reachable from every tester's machine.

1. Set the API target before starting Vite:

   ```powershell
   cd wil-kpi-frontend
   npm install
   $env:VITE_API_TARGET = 'http://<backend-host>:8080'
   npm run dev -- --host 0.0.0.0
   ```

2. The backend must allow each frontend origin:

   ```properties
   app.cors.allowed-origins=http://<tester-ip>:5173,http://<another-tester-ip>:5173
   ```

3. Browser cookie rules matter:
   - Local frontend and local backend on `localhost` work with `AUTH_COOKIE_SAME_SITE=Lax` and `AUTH_COOKIE_SECURE=false`.
   - Production HTTPS should use `AUTH_COOKIE_SECURE=true`.
   - If the frontend and backend are on different sites, cookies may not be sent with `SameSite=Lax`. Prefer a same-origin reverse proxy, or use `AUTH_COOKIE_SAME_SITE=None` with HTTPS.

### Verification commands

```powershell
cd kpi-backend
.\mvnw.cmd test
```

```powershell
cd wil-kpi-frontend
npm run lint
npm run build
```

## Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| Backend fails to start with `app.auth.jwt-secret must be at least 32 bytes` | Missing or short JWT secret | Set `app.auth.jwt-secret` or `JWT_SECRET` to a long random value. |
| Backend cannot connect to database | Wrong DB host/port/name/user/password or SSL setting | Check `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, and `DB_SSLMODE`. Confirm the DB is reachable. |
| Port `8080` already in use | Another backend or process is using the port | Find it with `netstat -ano \| findstr :8080`, then stop that PID or run the backend with another `SERVER_PORT`. |
| Flyway checksum or migration error | An already-applied migration was edited | Do not edit applied migrations. Add a new migration such as `V4__...sql`. For a disposable local DB, recreate the database. |
| Frontend shows proxy/network errors | Backend is down or wrong API target | Check `/actuator/health`, confirm `VITE_API_TARGET`, then restart Vite after changing the env var. |
| Login succeeds but API calls return `401` | Session cookie is not being sent | Use the Vite proxy or same-origin reverse proxy. For local HTTP use cookie secure `false`; for HTTPS use `true`. |
| API calls return `403 CSRF_REQUIRED` | Missing CSRF header on unsafe requests | The app client sends `X-Requested-With: XMLHttpRequest`. If using curl or Postman, add that header to POST/PUT requests. |
| Page says `Access denied` | Role does not have access to that page | Check the role. Owners cannot open admin pages; leadership is read-only. Click **Back to dashboard** or open `/app`. |
| After login, redirected to a restricted page | Login reused a saved `from` URL | Open `/app` manually, or change the saved redirect so only role-allowed pages are used. |
| `npm run dev` fails | Dependencies missing or unsupported Node version | Run `npm install` and use Node.js 20+. |
| Tests fail with database connection errors | Test DB config does not match local PostgreSQL | Adjust `kpi-backend/src/test/resources/application.properties` or provide the expected `kpi_test` database/user. |
| Must change password banner appears | Admin issued account with forced password change | Open **Change password** and set a new password before continuing. |

## Deploying the system

There is no Dockerfile or CI pipeline in the repository yet. The current deployment model is: PostgreSQL database, one Spring Boot backend process, and one static frontend build.

### 1. Database

1. Create a production PostgreSQL database and user.
2. Grant the user permission to create and modify tables.
3. Point the backend at that database with `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, and `DB_SSLMODE`.
4. Flyway runs `V1__init.sql`, `V2__seed.sql`, and `V3__seed_cycles.sql` on startup.
5. Back up the database before any deployment that includes a new migration.

### 2. Backend

Build the jar:

```powershell
cd kpi-backend
.\mvnw.cmd -q clean package -DskipTests
```

Run it with environment variables:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:DB_HOST = '<db-host>'
$env:DB_PORT = '5432'
$env:DB_NAME = '<db-name>'
$env:DB_USER = '<db-user>'
$env:DB_PASSWORD = '<db-password>'
$env:DB_SSLMODE = 'require'
$env:JWT_SECRET = '<random-secret-at-least-32-bytes>'
$env:AUTH_COOKIE_SECURE = 'true'
$env:AUTH_COOKIE_SAME_SITE = 'Lax'
$env:CORS_ORIGINS = 'https://<frontend-domain>'

java -jar target\kpi-backend-0.0.1-SNAPSHOT.jar
```

For a Linux service, store those values in a protected env file and run the jar with a process manager such as `systemd`. Do not put real secrets in the repository.

### 3. Frontend

Build static files:

```powershell
cd wil-kpi-frontend
npm ci
npm run build
```

Serve the `dist/` directory with Nginx, Caddy, Apache, Netlify, Vercel, or another static host. For React Router, configure a fallback so unknown routes return `index.html`.

Recommended production setup is a same-origin reverse proxy: the browser loads the frontend from one domain and calls `/api/...` on that same domain, while the proxy forwards `/api` to the Spring Boot backend. This avoids most CORS and cookie issues.

Minimal Nginx example:

```nginx
server {
    listen 443 ssl;
    server_name your-domain;

    root /var/www/wil-kpi-frontend/dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

### 4. Production checklist

- Use HTTPS.
- Set `AUTH_COOKIE_SECURE=true`.
- Use a long random `JWT_SECRET` and rotate it if it was ever exposed.
- Restrict `CORS_ORIGINS` to the real frontend domain.
- Keep `application-local.properties`, `.env`, keys, and passwords out of Git.
- Create user accounts through the administrator screen and share credentials securely.
- Back up PostgreSQL before migrations and before major releases.
- Verify `GET /actuator/health` after backend deployment.
- Test login, KPI create, check-in submit, review, dashboard, analytics, recommendations, action plans, reports, and CSV export after frontend deployment.
- Confirm `GET /api/v1/monitoring/history` and `GET /api/v1/action-plans` return `200` after Flyway migrations.

## Current implementation notes

- Major modules are implemented end-to-end and verified with backend tests, frontend lint/build, and API smoke tests.
- Flyway migration `V4__action_plans.sql` adds persisted action-plan storage and indexes.
- Recommendations are derived from live monitoring data; they are advisory only until an administrator approves them into an action plan.
- Cycles, categories, and root-cause tags are seeded through Flyway migrations; the current UI does not provide editors for these reference lists.
- Evidence is stored as a reference (`kind`, `storage_key_or_url`, `original_name`); direct binary upload is not part of the current UI.
- Role screens are intentionally limited: KPI owners do not see administrator tools, and leadership receives a read-only workspace.
