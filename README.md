# auth0-spring-secure-api

Spring Boot 3 application secured with **Auth0** showing:

- OAuth2/OIDC login & logout (Regular Web App)
- **Role‑based** access using Auth0 Roles → mapped to Spring `ROLE_*`
- Auth0 **Management API** integration (create & list users)
- **Dev profile**: stateless HTTP Basic for `/admin/**` to simplify local testing

---

## Table of Contents
- [Architecture & Flow](#architecture--flow)
- [Project Structure](#project-structure)
- [Auth0 Setup](#auth0-setup)
- [Configuration](#configuration)
- [Running](#running)
- [Endpoints](#endpoints)
- [Troubleshooting](#troubleshooting)
- [Security Notes](#security-notes)
- [License](#license)

---

## Architecture & Flow

### High‑level
- **Public**: `GET /` renders a simple home page.
- **Login**: visiting `GET /profile` triggers Auth0 OIDC login.
- **Admin (prod)**: `GET /admin/ui/users` and `POST|GET /admin/users` require `ROLE_ADMIN` (from Auth0 roles claim).
- **Admin (dev)**: with `SPRING_PROFILES_ACTIVE=dev`, `/admin/**` is protected by stateless **HTTP Basic** (creds from `.env`) and **does not use OAuth2**.

### OIDC (user) flow
1. `/profile` requires auth → Spring redirects to `/oauth2/authorization/auth0`.
2. Auth0 Universal Login authenticates the user.
3. A **Post‑Login Action** adds roles to the ID Token at `https://spring-boot.example.com/roles`.
4. Spring exchanges code for tokens and builds an `OidcUser`.
5. A custom `oidcUserService()` maps the roles claim → `ROLE_*` authorities.
6. `profile.html` displays name, email, and **all claims**.

### Management API flow (server‑to‑server)
1. Controller calls `Auth0ManagementService`.
2. Service obtains a **M2M access token** via `client_credentials`:
   `POST https://{domain}/oauth/token` (audience `https://{domain}/api/v2/`).
3. Service calls:
    - `POST /api/v2/users` to create a DB user, or
    - `GET /api/v2/users` to list users.

#### Sequence (OIDC login)
```mermaid
sequenceDiagram
    autonumber
    participant U as User (Browser)
    participant App as Spring Boot App
    participant Auth0 as Auth0 (Tenant)
    U->>App: GET /profile
    App-->>U: 302 to /oauth2/authorization/auth0
    U->>Auth0: GET /authorize (Universal Login)
    Auth0-->>U: Login page
    U->>Auth0: Credentials
    Auth0->>Auth0: Post-Login Action adds roles claim
    Auth0-->>U: 302 to /login/oauth2/code/auth0?code=...
    U->>App: GET /login/oauth2/code/auth0
    App->>Auth0: POST /oauth/token (code exchange)
    Auth0-->>App: ID token (+ access token)
    App->>App: Map roles claim → ROLE_ADMIN via oidcUserService()
    App-->>U: Render /profile (claims visible)
```

#### Sequence (Management API)
```mermaid
sequenceDiagram
    autonumber
    participant Admin as Admin (App)
    participant App as Spring Boot App
    participant Auth0 as Auth0 (Tenant)
    Admin->>App: POST /admin/users {email,password}
    App->>Auth0: POST /oauth/token (client_credentials, M2M)
    Auth0-->>App: access_token (Mgmt API)
    App->>Auth0: POST /api/v2/users (Bearer token)
    Auth0-->>App: { user_id, email, ... }
    App-->>Admin: 200 OK (JSON)
```

---

## Project Structure

```
src/main/java/com/vbarcan/auth0/spring/secure/api/
├── Application.java
│   └─ Spring Boot entry point (root package enables component scanning).
│
├── config/
│   ├── SecurityConfig.java
│   │   • PROD chain (always active):
│   │       - Public: "/", static assets
│   │       - "/admin/**": hasRole("ADMIN") (from Auth0 roles claim)
│   │       - All other endpoints: authenticated (OIDC login)
│   │       - oauth2Login(...) wired with custom oidcUserService()
│   │   • DEV chain (only with SPRING_PROFILES_ACTIVE=dev):
│   │       - Matches ONLY "/admin/**"
│   │       - Stateless HTTP Basic (username/password from .env)
│   │       - oauth2Login/formLogin disabled so browser gets a Basic challenge
│   │
│   └── WebClientConfig.java
│       • Provides a singleton WebClient for Auth0 Management API calls.
│
├── controller/
│   ├── HomeController.java
│   │   • GET "/" → home.html (public)
│   │   • GET "/profile" → profile.html (secured, shows OIDC claims)
│   │   • GET "/me/roles" → returns current authorities (handy to debug)
│   │
│   ├── AdminController.java
│   │   • JSON API for admin:
│   │       - POST "/admin/users"  {email,password} → creates Auth0 user
│   │       - GET  "/admin/users"  → lists users (raw JSON)
│   │
│   └── AdminUiController.java
│       • GET "/admin/ui/users" → renders templates/admin/users.html
│         with a simple table of Auth0 users.
│
└── service/
    └── Auth0ManagementService.java
        • getManagementToken(): client_credentials to /oauth/token
        • createDbUser(email, pass): POST /api/v2/users
        • listUsers(): GET /api/v2/users
```

```
src/main/resources/
├── templates/
│   ├── home.html           # public landing page
│   ├── profile.html        # shows name/email + all ID token claims
│   └── admin/users.html    # admin UI table (list users)
│
├── application.yml         # uses ${...} env placeholders (see .env below)
└── static/                 # (optional) place CSS/JS/images here
```

> `application.properties.bkp` is a leftover backup and not used once `application.yml` exists.

---

## Auth0 Setup

1) **Regular Web App**
- Allowed Callback: `http://localhost:8080/login/oauth2/code/auth0`
- Allowed Logout: `http://localhost:8080/`
- Allowed Web Origins: `http://localhost:8080`

2) **M2M App** → authorize **Auth0 Management API** with scopes:
- `create:users`, `read:users`

3) **Post‑Login Action** (Actions → Triggers → **post-login**):
```js
exports.onExecutePostLogin = async (event, api) => {
  const ns = 'https://spring-boot.example.com/';
  const roles = (event.authorization && event.authorization.roles) || [];
  api.idToken.setCustomClaim(ns + 'roles', roles);
};
```

4) **Roles**: create role `ADMIN`; assign it to your admin user.

---

## Configuration

Create a **`.env`** (never commit this file):

```
AUTH0_DOMAIN=your-tenant.us.auth0.com
AUTH0_CLIENT_ID=xxxxx                 # Regular Web App
AUTH0_CLIENT_SECRET=xxxxx

AUTH0_MGMT_CLIENT_ID=yyyyy            # M2M App
AUTH0_MGMT_CLIENT_SECRET=yyyyy

# Dev-only (HTTP Basic for /admin/**)
APP_ADMIN_USERNAME=admin
APP_ADMIN_PASSWORD=ChangeMe123!
```

`src/main/resources/application.yml` (uses the env vars above):

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          auth0:
            client-id: ${AUTH0_CLIENT_ID}
            client-secret: ${AUTH0_CLIENT_SECRET}
            scope: openid,profile,email
        provider:
          auth0:
            issuer-uri: https://${AUTH0_DOMAIN}/
server:
  port: 8080

auth0:
  domain: ${AUTH0_DOMAIN}
  management:
    client-id: ${AUTH0_MGMT_CLIENT_ID}
    client-secret: ${AUTH0_MGMT_CLIENT_SECRET}
    audience: https://${AUTH0_DOMAIN}/api/v2/
```

`.gitignore` (ensure secrets aren’t committed):
```
# IDE & build
.idea/ *.iml target/ .DS_Store

# Secrets
.env
*.env
application-local.yml
```

---

## Running

### Prod‑style (OIDC only; admin via Auth0 roles)
```bash
export $(cat .env | xargs)
./mvnw spring-boot:run
# Home:     http://localhost:8080/
# Profile:  http://localhost:8080/profile     (will redirect to Auth0)
# Admin UI: http://localhost:8080/admin/ui/users  (requires ROLE_ADMIN)
```

### Dev profile (stateless HTTP Basic for /admin/**)
```bash
export $(cat .env | xargs)
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run

# Create user (HTTP Basic)
curl -u "$APP_ADMIN_USERNAME:$APP_ADMIN_PASSWORD" \
  -H "Content-Type: application/json" \
  -d '{"email":"test.user@example.com","password":"Password123!"}' \
  http://localhost:8080/admin/users

# List users (HTTP Basic)
curl -u "$APP_ADMIN_USERNAME:$APP_ADMIN_PASSWORD" \
  http://localhost:8080/admin/users

# Admin UI in browser (will prompt for Basic Auth)
http://localhost:8080/admin/ui/users
```

---

## Endpoints

- `GET /` → `home.html` (public)
- `GET /profile` → OIDC login then `profile.html`
- `GET /me/roles` → (debug) prints Spring authorities
- `GET /admin/ui/users` → Admin UI table (prod: ROLE_ADMIN; dev: Basic Auth)
- `GET /admin/users` → JSON list of Auth0 users
- `POST /admin/users` → create user via Management API (`{ "email": "...", "password": "..." }`)

---

## Troubleshooting

- **302 to `/oauth2/authorization/auth0`** when hitting admin in dev  
  → `/admin/**` is still protected by OIDC; ensure you’re running with `SPRING_PROFILES_ACTIVE=dev` so the **Basic** chain is active and OAuth2 is **disabled** for `/admin/**`.

- **403 on POST** to `/admin/users`  
  → Add/verify `csrf(csrf -> csrf.disable())` on the chain handling that endpoint.

- **401/403 from `https://.../oauth/token`**  
  → Wrong M2M client id/secret or audience; or M2M app not **authorized** on the **Auth0 Management API** with `create:users`/`read:users`.

- **No `ROLE_ADMIN` after login**  
  → Role not assigned to user, Post‑Login Action not in flow, or `oauth2Login(... userInfoEndpoint(... oidcUserService(...)))` not wired.  
  Debug via `GET /me/roles` (returns current authorities).

- **Browser keeps redirecting to Auth0 instead of Basic (dev)**  
  → Clear SSO via  
  `https://{domain}/v2/logout?client_id=WEB_APP_CLIENT_ID&returnTo=http://localhost:8080/`  
  and ensure the **dev admin chain** is *stateless* and has **OAuth2 disabled**.

---

## Security Notes
- **Do not** commit `.env` (your secrets). `.gitignore` includes it.
- The dev-only admin chain is annotated `@Profile("dev")`; it won’t load in prod.
- In prod, admin access is controlled solely by Auth0 roles; the claim is mapped to `ROLE_ADMIN` via a custom `oidcUserService()`.



## Architecture Diagrams

> These Mermaid diagrams render on GitHub automatically.

### 1) OIDC Login (Prod: Admin via Auth0 Roles)

```mermaid
sequenceDiagram
    autonumber
    participant U as User
    participant B as Browser
    participant A as Spring Boot App
    participant H as Auth0 (Authorization Server)
    participant O as OidcUserService

    U->>B: Open /profile
    B->>A: GET /profile
    A-->>B: 302 /oauth2/authorization/auth0
    B->>H: GET /authorize (login)
    U->>H: Enter credentials
    H-->>B: 302 /login/oauth2/code/auth0?code=...
    B->>A: GET /login/oauth2/code/auth0 (code)
    A->>H: POST /oauth/token (code exchange)
    H-->>A: id_token + access_token
    A->>O: Load & map roles claim → ROLE_*
    O-->>A: OidcUser (authorities include ROLE_ADMIN if assigned)
    A-->>B: 302 /profile
    B->>A: GET /profile
    A-->>B: 200 profile.html (name, email, claims)
```

### 2) Management API (Create/List Users)

```mermaid
sequenceDiagram
    autonumber
    participant Admin as Admin (ROLE_ADMIN)
    participant C as Browser/curl
    participant A as Spring Boot App
    participant S as Auth0ManagementService
    participant H as Auth0 (Token Endpoint)
    participant M as Auth0 Management API

    Admin->>C: Call POST /admin/users {email,password}
    C->>A: POST /admin/users (authorized as ROLE_ADMIN)
    A->>S: createDbUser(email,password)
    S->>H: POST /oauth/token (client_credentials)
    H-->>S: access_token (for Management API)
    S->>M: POST /api/v2/users (Bearer access_token)
    M-->>S: 201 Created (user JSON)
    S-->>A: Return user JSON
    A-->>C: 200 OK (user JSON)
```

---

## Acknowledgments

This project was inspired by and follows the structure of the Baeldung tutorial on Spring Security with Auth0, and it references Auth0’s official documentation for the Management API.

- Baeldung: [Spring Security and Auth0](https://www.baeldung.com/spring-security-auth0)
- Auth0 Docs: [Management API](https://auth0.com/docs/manage-users/user-accounts/management-api), [Actions – Post-Login](https://auth0.com/docs/customize/actions/flows-and-triggers/login-flow)

> This repository is independently maintained. Any adaptations, extensions, or mistakes are mine.


## License
This project is licensed under the MIT License — see [LICENSE](./LICENSE) for details.
