# DomiFlow — delivery marketplace for Bogotá

DomiFlow is a full-stack delivery platform: a shopping experience for customers, operational dashboards for merchants and couriers, and a CRM for administrators. Orders, inventory, coupons, deliveries and payments (Wompi Sandbox) are handled end-to-end by a Spring Boot API on top of PostgreSQL (Supabase).

The user interface is in Spanish (it targets Bogotá, Colombia). All merchants in the demo data are fictional.

![DomiFlow landing page, Coral theme](docs/screenshots/landing-coral.png)

## Table of contents

- [Highlights](#highlights)
- [Screenshots](#screenshots)
- [Themes](#themes)
- [Architecture](#architecture)
- [Security](#security)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [API overview](#api-overview)
- [Useful commands](#useful-commands)
- [Deployment checklist](#deployment-checklist)
- [License](#license)

## Highlights

- **Four role-based workspaces** — customer (`/cliente`), merchant (`/comercio`), courier (`/repartidor`) and administrator/CRM (`/admin`), each with its own navigation and route guard.
- **Transactional orders** — row-level locking of inventory, product snapshots, stock movements, coupon redemption limits and an explicit order/delivery state machine.
- **Payments** — Wompi Sandbox hosted checkout with server-side SHA-256 integrity signatures and verified webhooks. The redirect URL is never trusted as proof of payment.
- **Maps** — delivery addresses with Google Places autocomplete, browser geolocation and a live map preview.
- **Five themes + system mode** — Coral, Bosque, Océano (light) and Noche, Aurora (dark), applied to every screen without per-page code.
- **Browser-only demo mode** — run the whole UI with no backend or database (`VITE_USE_MOCK=true`).

## Screenshots

| Customer catalog (Coral) | Customer catalog (Noche, dark) |
|---|---|
| ![Catalog in the Coral theme](docs/screenshots/catalog-coral.png) | ![Catalog in the Noche dark theme](docs/screenshots/catalog-noche.png) |

| Admin CRM (Aurora, dark) | Merchant dashboard (Océano) |
|---|---|
| ![Admin dashboard in the Aurora theme](docs/screenshots/admin-aurora.png) | ![Merchant dashboard in the Océano theme](docs/screenshots/merchant-oceano.png) |

| Courier workspace (Noche) | Sign in (Aurora) |
|---|---|
| ![Courier deliveries in the Noche theme](docs/screenshots/courier-noche.png) | ![Sign-in page in the Aurora theme](docs/screenshots/signin-aurora.png) |

| Theme picker | Mobile (Coral) |
|---|---|
| ![Theme picker popover](docs/screenshots/theme-picker.png) | <img src="docs/screenshots/mobile-catalog-coral.png" alt="Mobile catalog" width="260" /> |

More captures live in [`docs/screenshots/`](docs/screenshots/).

## Themes

| Theme | Mode | Personality |
|---|---|---|
| **Coral** (default) | Light | Warm coral and cream |
| **Bosque** | Light | Fresh emerald on stone |
| **Océano** | Light | Calm blue on slate |
| **Noche** | Dark | Warm dark with coral accents |
| **Aurora** | Dark | Deep navy with violet accents |
| **Sistema** | Auto | Follows the OS light/dark preference live |

Users switch themes from the palette button in the header, on the sign-in pages, or under **Mi perfil → Apariencia**. The choice is stored per device and synced across open tabs; an inline script in `index.html` applies it before the first paint, so there is no flash of the wrong theme.

**How it works.** `tailwind.config.js` maps every colour utility (`bg-white`, `text-slate-700`, `bg-green-100`, `bg-brand-600`…) to a CSS variable such as `--c-slate-700`. `front/scripts/generate-themes.mjs` writes those variables for each theme into `front/styles/themes.css`. Dark themes invert each scale (50 ↔ 950, 100 ↔ 900…), so every "light background + dark text" pair keeps its contrast without touching components. To add a theme, append an entry to the `THEMES` array in the generator, add its id to the inline script in `index.html`, and run `npm run themes` (also run automatically by `npm run build`).

## Architecture

```text
.
├── front/                         React 18 + Vite + Tailwind
│   ├── components/                Shared UI (layout, buttons, inputs, theme switcher…)
│   ├── context/                   Auth, cart, notifications, toasts, theme
│   ├── hooks/                     Data fetching (useFetch with polling)
│   ├── lib/                       API client, constants, formatters, maps, theme, demo DB
│   ├── pages/                     cliente/, comercio/, repartidor/, admin/, auth/, shared/
│   ├── scripts/generate-themes.mjs
│   ├── styles/themes.css          Generated theme tokens
│   └── App.jsx                    Routes and role guards
├── backend/                       Spring Boot 3.3 + Java 17 REST API
│   └── src/main/java/co/domiflow/api/
│       ├── controller/            Thin HTTP layer, one controller per domain
│       ├── dto/                   Validated request records (@Valid)
│       ├── service/               Business rules and transactions (JdbcTemplate)
│       ├── security/              JWT, filter chain, rate limiting, password policy
│       ├── error/                 Global exception handling with consistent JSON errors
│       └── common/                Roles, input parsing and JSON helpers
│   └── src/test/java/             JWT, rate limiter, password policy, Wompi signature and security-rule tests
├── supabase-import/               Schema, upgrade script and demo seed for Supabase
├── docs/screenshots/              README images
├── DEMO_ACCOUNTS.md               Demo credentials
└── LICENSE
```

**Backend layers.** Controllers only translate HTTP ⇄ validated request records and delegate to services. Services own SQL and `@Transactional` boundaries. Domains: auth/profile, catalog & coupons, addresses, orders, payments (Wompi), merchant portal (`/my/**`), deliveries/couriers, notifications and admin/CRM.

**Data model.** `backend/src/main/resources/db/schema.sql` is the canonical PostgreSQL schema (identity, addresses, merchants, schedules, catalog, inventory, promotions, coupons, orders, payments, deliveries, notifications and ratings, with foreign keys, constraints, indexes, triggers and views). `supabase-import/00_schema_supabase.sql` is the same schema for Supabase's SQL editor; `01_upgrade_existing.sql` upgrades an older DomiFlow database in place.

**Frontend.** React Router route guards (`RequireAuth`, `RoleGate`) mirror the API's role rules for UX; the API is always the source of truth. `lib/api.js` is the single HTTP client and transparently switches to the in-browser demo database when `VITE_USE_MOCK=true`.

## Security

Backend:

- Stateless JWT (HS256) with issuer, audience, `jti` and expiry checks; the secret must be at least 32 bytes and placeholder secrets are rejected at startup. Every request re-reads the user's role and active flag from the database, so deactivation and role changes take effect immediately.
- Role rules enforced twice: URL-level rules in `SecurityConfig` (`/api/admin/**` → admin, `/api/my/**` → merchant, `/api/courier/**` → courier…) and ownership checks inside services (a customer can only read their orders, a merchant only their products, a courier only their deliveries).
- Only `GET` catalog routes, `GET /payments/provider`, `POST` login/register, the Wompi webhook and `/actuator/health` are public.
- BCrypt (cost 12) password hashing, a password policy (8–72 chars, at least one letter and one digit) and constant-time login that does not reveal whether an email exists.
- In-memory rate limiting, returning `429` with `Retry-After`: login (10 failures / 15 min per email + IP, 50 per IP), registration (5 / hour per IP) and coupon validation (30 / min per user). It is per instance; use a shared store such as Redis if you scale out.
- Validated request records (`@Valid`) for admin and merchant endpoints; parameterised SQL everywhere.
- Security headers on every response (HSTS, CSP `default-src 'none'`, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`, `Permissions-Policy`, COOP/CORP) and `Cache-Control: no-store` on the API.
- List endpoints are capped (orders and deliveries 200, admin users 500) and query parameters such as order status are validated.
- Consistent JSON errors; stack traces and internal messages are never returned.
- Wompi: amounts are computed on the server, the integrity signature is generated server-side, and webhook checksums are compared in constant time before any order or payment is updated.
- CORS restricted to configured origins; no cookies are used, so there is no CSRF surface.

Frontend:

- No cookies (`credentials: 'omit'`); expired JWTs are discarded client-side and the session ends automatically.
- Request timeouts and friendly handling of `401`/`429`.
- Post-login redirects only to internal paths allowed for the user's role (no open redirects).
- Images are rendered only from `https://` URLs, with `referrerPolicy="no-referrer"`.
- Secrets never live in `VITE_*` variables; only the restricted Google Maps browser key does.
- Dev/preview servers send `nosniff`, `X-Frame-Options`, `Referrer-Policy` and `Permissions-Policy` headers.

## Getting started

### Requirements

- Node.js 18+ and npm
- Java 17 and Maven 3.9+
- A Supabase project (or any PostgreSQL 14+ database) for the full stack

### Option A — browser-only demo (fastest)

```bash
cd front
cp .env.example .env          # PowerShell: Copy-Item .env.example .env
# set VITE_USE_MOCK=true in .env
npm install
npm run dev
```

Open http://localhost:5173 and sign in with any account from [DEMO_ACCOUNTS.md](DEMO_ACCOUNTS.md) (section 2, password `Demo1234`). Demo mode stores data in `localStorage` and never calls the API or Supabase. Payments are disabled in this mode.

### Option B — full stack

1. **Database.** In Supabase → SQL Editor run `supabase-import/00_schema_supabase.sql` (new project) **or** `01_upgrade_existing.sql` (existing DomiFlow database — back it up first; never run both). Then run `02_media_and_demo_seed.sql` to load fictional merchants, products, inventory, coupons and demo users.
2. **API.**

   ```bash
   cd backend
   cp .env.example .env        # fill in the values, see Configuration
   mvn spring-boot:run         # http://localhost:8080
   ```

3. **Web app.**

   ```bash
   cd front
   cp .env.example .env        # keep VITE_USE_MOCK=false
   npm install
   npm run dev                 # http://localhost:5173, /api is proxied to :8080
   ```

4. Sign in with the seeded accounts in [DEMO_ACCOUNTS.md](DEMO_ACCOUNTS.md) (section 1). Each role is redirected to its own workspace after login.

## Configuration

### `backend/.env`

| Variable | Description |
|---|---|
| `SUPABASE_DB_URL` | JDBC URL from Supabase → *Session pooler*, e.g. `jdbc:postgresql://HOST:5432/postgres?sslmode=require` |
| `SUPABASE_DB_USER` / `SUPABASE_DB_PASSWORD` | Database user and password (not an API key) |
| `JWT_SECRET` | Random secret, at least 32 bytes (e.g. `openssl rand -base64 48`) |
| `JWT_EXPIRATION_HOURS` | Token lifetime (default 8) |
| `DB_POOL_SIZE` | Hikari pool size |
| `FRONTEND_ORIGIN` | Allowed CORS origin(s), comma-separated (`*` is rejected) |
| `FORWARD_HEADERS_STRATEGY` | `none` by default; `native` only behind a trusted reverse proxy |
| `WOMPI_ENVIRONMENT` | `sandbox` (the only supported value) |
| `WOMPI_PUBLIC_KEY`, `WOMPI_INTEGRITY_SECRET`, `WOMPI_EVENTS_SECRET` | Wompi Sandbox keys (`pub_test_…`, `test_integrity_…`, `test_events_…`) |

See [`backend/.env.example`](backend/.env.example) for the full list. Never put database passwords, `service_role` keys or Wompi secrets in the frontend.

### `front/.env`

| Variable | Description |
|---|---|
| `VITE_USE_MOCK` | `true` for the browser-only demo, `false` to use the API |
| `VITE_API_URL` | API base path, `/api` by default |
| `VITE_DEV_API_TARGET` | Where the Vite dev server proxies `/api` (default `http://localhost:8080`) |
| `VITE_GOOGLE_MAPS_API_KEY` | Browser key with **Maps JavaScript API** and **Places API (New)** enabled, restricted by HTTP referrer |

### Wompi Sandbox

Create a merchant in the [Wompi dashboard](https://comercios.wompi.co/), switch to the test environment and copy the test keys into `backend/.env`. The flow:

1. The API creates a unique payment attempt, takes the authoritative order total, converts it to cents and signs it (SHA-256 integrity signature).
2. The browser is redirected to Wompi's hosted checkout.
3. Wompi calls `POST /api/webhooks/wompi`; the API verifies the event checksum and only then updates `orders`, `payments` and `payment_attempts`.

To receive webhooks locally, expose port `8080` through an HTTPS tunnel (ngrok, Cloudflare Tunnel…) and set `https://<tunnel>/api/webhooks/wompi` as the events URL in the Sandbox dashboard. Use Wompi's [Sandbox test data](https://docs.wompi.co/docs/colombia/datos-de-prueba-en-sandbox/). Details: [`backend/WOMPI_SANDBOX_SETUP.md`](backend/WOMPI_SANDBOX_SETUP.md). Sandbox never moves real money; review Wompi's current plans and fees before going to production.

## API overview

All routes are prefixed with `/api`. Protected routes expect `Authorization: Bearer <token>`.

| Domain | Representative routes | Access |
|---|---|---|
| Session | `POST /auth/register`, `POST /auth/login`, `GET /auth/me`, `PUT /profile` | Public / authenticated |
| Catalog | `GET /categories`, `GET /merchants`, `GET /merchants/{id}`, `POST /cart/validate`, `GET /coupons/validate` | Public `GET` / authenticated |
| Addresses | `GET/POST /addresses`, `PUT/DELETE /addresses/{id}`, `PATCH /addresses/{id}/default` | Owner |
| Orders & payments | `GET/POST /orders`, `GET /orders/{id}`, `PATCH /orders/{id}/status`, `POST /orders/{id}/rating`, `POST /orders/{id}/payments/wompi/session`, `GET /payments/provider`, `POST /webhooks/wompi` | Role + ownership |
| Merchant portal | `/my/merchant`, `/my/products`, `/my/products/{id}/stock`, `/my/categories` | Merchant |
| Deliveries | `GET /deliveries`, `POST /deliveries/{id}/take`, `PATCH /deliveries/{id}/status`, `PATCH /courier/availability` | Courier (status: courier or admin) |
| Notifications | `GET /notifications`, `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all` | Authenticated |
| CRM | `/admin/stats`, `/admin/users`, `/admin/merchants`, `/admin/employees`, `/admin/couriers`, `/admin/deliveries`, `/admin/payments` | Administrator |

Errors always use the shape `{ "message": "…" }` (plus `errors` for validation failures and `outOfStock` for stock conflicts). Health check: `GET /actuator/health` (public, no details).

## Useful commands

| Where | Command | What it does |
|---|---|---|
| `front/` | `npm run dev` | Development server |
| `front/` | `npm run build` | Regenerate themes and build to `front/dist/` |
| `front/` | `npm run themes` | Regenerate `styles/themes.css` |
| `front/` | `npm run typecheck` | TypeScript check |
| `front/` | `npm run preview` | Serve the production build |
| `backend/` | `mvn spring-boot:run` | Run the API |
| `backend/` | `mvn test` | Run the backend test suite |
| `backend/` | `mvn package` | Build the executable JAR |

## Deployment checklist

- Serve both apps over HTTPS and set `FRONTEND_ORIGIN` to the real web origin(s).
- Generate a fresh `JWT_SECRET`; rotate or delete every demo account from the seed.
- If the API runs behind a reverse proxy, set `FORWARD_HEADERS_STRATEGY=native` so rate limiting sees real client IPs — only when the proxy overwrites `X-Forwarded-For`.
- Serve the web build with a Content Security Policy, for example (the hash covers the inline theme script in `index.html`; recompute it if you edit that script):

  ```text
  default-src 'self'; script-src 'self' 'sha256-kMjiYr9ttrvAw6B4rlIU3ztQpENax6u7SP/3Hwkoufo=' https://maps.googleapis.com;
  style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src https://fonts.gstatic.com;
  img-src 'self' https: data:; connect-src 'self' https://*.googleapis.com;
  form-action 'self' https://checkout.wompi.co; frame-ancestors 'none'; base-uri 'self'
  ```

- Restrict the Google Maps key by referrer and API.
- Move Wompi to production keys only after reviewing refunds, reconciliation and webhook monitoring.

## License

Released under the [MIT License](LICENSE).
