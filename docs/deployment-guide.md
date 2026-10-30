# PlacementDesk Hosted Release Candidate Deployment Guide

## 1. Architecture Overview

PlacementDesk release candidate is architected for split-tier cloud deployment:

| Layer | Service / Provider | Purpose | Runtime / Stack |
| :--- | :--- | :--- | :--- |
| **Frontend** | Vercel | Fast global edge delivery for React SPA | Node 20 / Vite static output (`dist`) |
| **Backend** | Render | Containerized Spring Boot application service | Eclipse Temurin JDK 21 (Docker container) |
| **Database** | Aiven / Managed MySQL | Production ACID datastore | MySQL 8.0+ with SSL enforcement |
| **Session** | MySQL (`SPRING_SESSION`) | Clustered, restart-durable user sessions | Spring Session JDBC |

```
[Browser / User]
       │
       ├───> [Vercel Edge CDN: placementdesk.vercel.app] (Static HTML/JS/CSS, SPA rewrites)
       │
       └───> [Render Web Service: placementdesk-backend.onrender.com] (Spring Boot 4 / Java 21)
                   │
                   └───> [Aiven / Cloud MySQL 8.0+] (Flyway migrations, JDBC sessions, InnoDB)
```

---

## 2. Production Environment Variables Reference

All credentials and sensitive configuration parameters are managed via environment variables. **No secrets are ever committed to version control.**

### 2.1 Backend Environment Variables (Render)

| Variable | Description | Required | Example / Default |
| :--- | :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | Yes | `prod` |
| `PORT` | Web server listening port (injected dynamically by Render) | Auto | `8081` (fallback) |
| `SPRING_DATASOURCE_URL` | JDBC connection URL with SSL enabled | Yes | `jdbc:mysql://<host>:<port>/placementdesk?useSSL=true&requireSSL=true` |
| `SPRING_DATASOURCE_USERNAME` | Database user with CRUD & DDL privileges | Yes | `placementdesk_admin` |
| `SPRING_DATASOURCE_PASSWORD` | Strong database password | Yes | `<secure-generated-db-password>` |
| `PLACEMENTDESK_CORS_ALLOWED_ORIGINS` | Comma-separated list of trusted frontend origins | Yes | `https://placementdesk.vercel.app` |
| `PLACEMENTDESK_SESSION_COOKIE_SAMESITE` | Cookie SameSite policy for cross-site cookie transmission | Yes | `None` |
| `PLACEMENTDESK_SESSION_COOKIE_SECURE` | Enforces HTTPS-only transmission for session cookies | Yes | `true` |
| `SPRING_MAIL_HOST` | Production SMTP host | Optional | `smtp.sendgrid.net` |
| `SPRING_MAIL_PORT` | Production SMTP port | Optional | `587` |
| `SPRING_MAIL_USERNAME` | SMTP account username | Optional | `apikey` |
| `SPRING_MAIL_PASSWORD` | SMTP API key or password | Optional | `<sendgrid-or-ses-api-key>` |
| `PLACEMENTDESK_SMTP_AUTH` | Enable SMTP authentication | Optional | `true` |
| `PLACEMENTDESK_SMTP_STARTTLS` | Enable TLS encryption for mail transmission | Optional | `true` |

### 2.2 Frontend Environment Variables (Vercel)

| Variable | Description | Required | Example |
| :--- | :--- | :--- | :--- |
| `VITE_API_BASE_URL` | Public HTTPS base URL of Render backend | Yes | `https://placementdesk-backend.onrender.com` |

---

## 3. Backend Deployment on Render

### 3.1 Docker Container Deployment

The backend contains a multi-stage Dockerfile located at `backend/Dockerfile`:
1. **Build Stage (`maven:3.9.9-eclipse-temurin-21`)**: Pre-fetches dependencies, executes compile and package (`mvn clean package -DskipTests -B`).
2. **Runtime Stage (`eclipse-temurin:21-jre-jammy`)**: Runs as a non-privileged system user (`spring:spring`), exposes port `${PORT}`, and launches the optimized jar.

### 3.2 Step-by-Step Render Setup

1. **Create Web Service**:
   - In Render Dashboard, click **New +** -> **Web Service**.
   - Connect the GitHub repository (`mdasif-x1/placementdesk`).
   - Branch: `feature/profile-polish-and-drive-drafts` (or `main` upon promotion).
   - Root Directory: `backend`.
   - Runtime: `Docker`.
   - Dockerfile Path: `./Dockerfile`.
   - Instance Type: Free or Starter.
2. **Configure Health Checks**:
   - **Health Check Path**: `/actuator/health` (or `/actuator/health/liveness`).
   - Render polls this endpoint during rolling deploy to ensure the application is completely initialized before routing incoming traffic.
3. **Configure Environment Variables**:
   - Set all variables listed in Section 2.1 under the **Environment** tab.
4. **Deploy**:
   - Trigger manual deploy or push to branch.
   - Observe build logs: Maven builds the jar, and container initializes.
   - Observe application logs: Spring Boot starts with profile `prod`, Flyway executes all pending schema migrations (up to `V34__add_performance_indexes.sql`), and Tomcat binds to `0.0.0.0:${PORT}`.

---

## 4. Frontend Deployment on Vercel

### 4.1 Single-Page Application (SPA) Routing Configuration

Because PlacementDesk uses React Router for client-side navigation (`/login`, `/tpo`, `/student`, `/student/applications`, etc.), static web servers return 404 when directly accessing or refreshing deep links.
This is resolved by `frontend/vercel.json`:
```json
{
  "rewrites": [
    {
      "source": "/(.*)",
      "destination": "/"
    }
  ]
}
```
All route requests are rewritten to `index.html`, where React Router resolves the view.

### 4.2 Step-by-Step Vercel Setup

1. **Import Project**:
   - In Vercel Dashboard, select **Add New...** -> **Project**.
   - Select GitHub repository `mdasif-x1/placementdesk`.
2. **Build & Development Settings**:
   - Framework Preset: `Vite`.
   - Root Directory: `frontend`.
   - Build Command: `pnpm run build` (or `npm run build`).
   - Output Directory: `dist`.
   - Install Command: `pnpm install` (or `npm install`).
3. **Environment Variables**:
   - `VITE_API_BASE_URL`: `https://placementdesk-backend.onrender.com`
4. **Deploy**:
   - Click **Deploy**. Vercel produces the optimized production bundle with tree-shaking and asset hashing.

---

## 5. Security & Session Integrity Across Origins

Deploying frontend on Vercel (`placementdesk.vercel.app`) and backend on Render (`placementdesk-backend.onrender.com`) introduces a cross-origin boundary. The system secures this boundary with:

### 5.1 SameSite=None and Secure Cookies

Browsers enforce third-party cookie restrictions across differing public suffix domains.
- In `application-prod.yml`:
  ```yaml
  placementdesk:
    session:
      cookie:
        same-site: None
        secure: true
  ```
- Both `SESSION` (Spring Session JDBC) and `XSRF-TOKEN` cookies carry `SameSite=None; Secure; Path=/`.
- In `SecurityConfig.java`, `CookieSerializer` and `CookieCsrfTokenRepository` customize the session and CSRF cookies accordingly.
- In `frontend/src/main.jsx`, all matching API calls set `credentials: 'include'` to ensure the session cookie is transmitted.

### 5.2 CSRF Protection with Absolute API URLs

- The frontend global fetch interceptor (`frontend/src/main.jsx`) checks if incoming requests target PlacementDesk backend (either relative `/api/**` or starting with `VITE_API_BASE_URL`).
- For mutating requests (`POST`, `PUT`, `DELETE`, `PATCH`), the interceptor extracts `XSRF-TOKEN` from `document.cookie` and injects the `X-XSRF-TOKEN` HTTP header.
- Token leakage to unrelated third-party domains is strictly prevented.

### 5.3 Restrictive CORS

- `SecurityConfig.java` parses `PLACEMENTDESK_CORS_ALLOWED_ORIGINS` dynamically.
- `allowCredentials: true` is enabled strictly for whitelisted domains.
- Allowed methods include: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`.

---

## 6. Cold-Start Handling and UX Resilience

Render free instances spin down after 15 minutes of inactivity. When a user arrives, the first request may experience a 30–50 second cold-start spin-up latency.

### 6.1 Safe Read Retries (`safeFetchRead`)

- PlacementDesk frontend employs `safeFetchRead` in `frontend/src/api/authApi.js`.
- Bounded retries: Maximum 2 retries with exponential backoff (`300ms`, `600ms`).
- **Strict Method Guard**: **ONLY `GET` requests** are retried on transient HTTP errors (`502`, `503`, `504`) or network timeouts.
- **Mutating Requests**: `POST`, `PUT`, `DELETE`, and `PATCH` requests are **never blindly replayed** on transient network failures, preventing duplicate drive submissions, duplicate applications, or duplicate offer issuances.

### 6.2 Instant First Paint

- Static assets (HTML, CSS, JS bundles) are delivered instantly from Vercel's global CDN Edge edge caches.
- The UI mounts immediately and displays graceful skeleton/loading states while the Render backend wakes up, preserving user confidence.

---

## 7. Verification and Pre-Flight Runbook

Before directing public users or interviewers to the hosted release candidate, verify the following checklist:

| Check | Target / Endpoint | Expected Result |
| :--- | :--- | :--- |
| **Health Liveness** | `GET https://<render-backend>/actuator/health/liveness` | `{"status":"UP"}` with HTTP 200 |
| **Health Readiness** | `GET https://<render-backend>/actuator/health/readiness` | `{"status":"UP"}` with HTTP 200 (database & disk check passed) |
| **OpenAPI Docs** | `GET https://<render-backend>/swagger-ui/index.html` | Swagger UI loads cleanly |
| **CSRF Bootstrap** | `GET https://<render-backend>/api/auth/csrf` | `{"headerName":"X-XSRF-TOKEN","parameterName":"_csrf","token":"..."}` |
| **Cross-Origin Auth** | `POST https://<render-backend>/api/auth/login` | Returns HTTP 200 with `Set-Cookie: SESSION=...; SameSite=None; Secure` |
| **SPA Deep Link** | Refresh `https://<vercel-frontend>/student` | Correctly renders Student Portal without 404 |
| **Mutating Action** | Apply for Drive / Update Profile | Succeeds with `X-XSRF-TOKEN` validated; no 403 CSRF error |

