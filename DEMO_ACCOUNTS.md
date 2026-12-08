# DomiFlow — demo accounts

These credentials exist **only for development and demos**. They are not real
administrator accounts or API keys. Never use them in production.

## 1. Full stack (Spring Boot API + Supabase)

Available after running `supabase-import/02_media_and_demo_seed.sql` on your database.

Shared password: `DomiDemo2026!`

| Role | Email |
|---|---|
| Administrator / CRM | `admin.demo@domiflow.test` |
| Customer | `cliente.demo@domiflow.test` |
| Courier | `domiciliario.demo@domiflow.test` |
| Restaurants | `comercio.r01@domiflow.test` … `comercio.r20@domiflow.test` |
| Grocery stores | `comercio.m01@domiflow.test` … `comercio.m04@domiflow.test` |
| Pharmacies | `comercio.d01@domiflow.test` … `comercio.d04@domiflow.test` |

## 2. Browser-only demo (no backend, no database)

Works only with `VITE_USE_MOCK=true` in `front/.env`. Data is stored in the
browser's `localStorage`.

Shared password: `Demo1234`

| Role | Email |
|---|---|
| Administrator | `admin@demo.com` |
| Customer | `cliente@demo.com` |
| Couriers | `repartidor@demo.com`, `repartidor2@demo.com` |
| Merchants | `comercio@demo.com`, `comercio2@demo.com`, `comercio3@demo.com`, `mercado@demo.com`, `farmacia@demo.com` |

Demo coupons: `BIENVENIDO10`, `PROMO5000`.

## Notes

- For the connected app use the accounts in section 1 and keep `VITE_USE_MOCK=false`.
- If a backend account does not exist, run the seed script on your Supabase database.
- Supabase, JWT, Google Maps and Wompi secrets are **not** in this file. Put them
  in the matching `.env` files and never commit or share them.
