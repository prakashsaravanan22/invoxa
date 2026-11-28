# Invoxa — generic Indian storefront

A lightweight Spring Boot storefront with phone-OTP customer login, a separate
password-protected admin area, cart/checkout, admin-generated GST invoices and
manual payment tracking. The frontend is plain HTML/CSS/JavaScript — no React.

## Stack

- Java 21+, Spring Boot 4.2, Spring Security (session auth + cookie CSRF)
- PostgreSQL only, Flyway migrations, Hibernate `validate`
- OpenPDF for on-demand invoice PDFs (no PDF storage in v1)
- Vanilla JS single-page customer UI and a separate direct-URL admin UI

## Run locally

1. Start PostgreSQL on `localhost:5433` with database `invoxa`, user `postgres`,
   password `root` (or override `SPRING_DATASOURCE_*`). Flyway creates the schema
   on first boot; no manual table setup is needed. If you have an older local
   database created by the previous `ddl-auto=update` app, drop and recreate it —
   Flyway is now the sole owner of the schema.
2. Set admin credentials (required to use the admin area):

   ```powershell
   $env:ADMIN_PHONE = "+919876543210"
   $env:ADMIN_PASSWORD = "Change-this-to-a-long-password"
   ```

3. Start the app:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. Customer store: <http://localhost:8080/>
   Admin console (direct URL only, never linked from the store): <http://localhost:8080/admin.html>

## Demo data for testing

`app.demo-data.enabled` defaults to `true` locally. On a fresh database it seeds
1000 products across 8 categories, one demo customer (`+919999999999`), and three
sample orders (awaiting invoice, invoiced, paid). Set `DEMO_DATA_ENABLED=false`
to disable seeding.

Dev OTP is fixed at `123456` (`app.demo-otp`) and every OTP/invoice message is
written to the application log by `LogNotificationSender`.

## Configuration

- `src/main/resources/org.properties` holds every organisation-specific value:
  app name, logo, address, phone, email, GSTIN, GST percentage, invoice prefix,
  currency and optional PDF logo path. Change this file for a new business; no
  org values are hardcoded in the UI or PDF.
- GST can be set per product in admin **Products → Create/Edit**. A blank product
  GST value uses the store-wide `org.gst-percent` default. `ORG_GST_ENABLED=false`
  excludes GST from carts, orders and invoices entirely; the default is `true`.
- `org.gst-options` and `catalog.category-options` provide comma-separated
  picklist suggestions for the admin GST and category fields. Both fields remain
  free-text inputs, so values outside the configured list are accepted.
  Override them with `ORG_GST_OPTIONS` / `CATALOG_CATEGORY_OPTIONS`.
- `src/main/resources/application.properties` holds infrastructure settings
  (datasource, Flyway, session cookies, OTP limits, notification providers).
- Secrets are supplied only through environment variables and are never exposed
  by `GET /api/config`.

### WhatsApp / SMS notifications

By default notifications are logged. To send via WhatsApp Cloud API set:

```text
WHATSAPP_ENABLED=true
WHATSAPP_ACCESS_TOKEN=...
WHATSAPP_PHONE_NUMBER_ID=...
WHATSAPP_TEMPLATE_NAME=invoice_ready
WHATSAPP_OTP_TEMPLATE_NAME=otp_code
```

The `invoice_ready` template should accept six body variables in order:
customer name, invoice number, invoice URL, org name, org phone, org email.
The `otp_code` template accepts one variable: the OTP. A different SMS adapter
can implement `NotificationSender` without changing callers.

## Core flows

1. Customer enters a phone number → `POST /api/auth/otp/request` → OTP is logged
   or delivered → `POST /api/auth/otp/verify` creates the account if needed and
   starts a session. OTPs expire after 5 minutes, allow 5 attempts and are
   rate-limited per number and IP.
2. Customer browses paginated/searchable products (`GET /api/products`), manages
   the cart (`/api/cart/**`) and checks out with an `Idempotency-Key` header
   (`POST /api/orders`). Stock is decremented under a pessimistic row lock.
3. Admin signs in via `POST /api/admin/auth/login` (phone + BCrypt password),
   reviews orders, clicks **Generate invoice** (`POST /api/admin/orders/{id}/invoice`),
   and later marks the order paid after receiving payment manually.
4. Invoice PDFs are generated from an immutable order snapshot and downloaded by
   the customer or admin from `GET /api/orders/{id}/invoice`. Each order line
   stores the effective GST rate at checkout, so later product/config changes do
   not alter old invoices. GST is a single percentage — no CGST/SGST split.

`GET /api/config` is public and feeds the store's branding/contact details.
`GET /actuator/health` is public for platform health checks.

## Deploy to Render

`render.yaml` provisions a starter web service and starter PostgreSQL database.
Set `ADMIN_PHONE`, `ADMIN_PASSWORD`, `APP_BASE_URL` and notification credentials
as secrets in the Render dashboard. `SESSION_COOKIE_SECURE=true` is set for HTTPS.
Flyway creates the schema on first boot; keep `JPA_DDL_AUTO=validate`.

## Tests

```powershell
.\mvnw.cmd test
```

The integration test covers admin login, product creation, OTP customer sign-in,
cart/checkout with stock decrement, authorization, invoice generation, PDF output,
manual payment marking and CSRF rejection.
