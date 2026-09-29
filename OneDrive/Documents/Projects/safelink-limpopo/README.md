# SafeLink Limpopo - Backend

Community safety and incident response API for Limpopo, South Africa.
Spring Boot 4.1.1, Java 21, PostgreSQL 16 + PostGIS, Spring Security + JWT.

> This README is being written in stages. The full setup guide, endpoint list and
> architecture section come later. For now it covers the account emails and trusted contacts / SOS.

## Accounts, passwords and email

### Password rule
A password must have at least 8 characters, an uppercase letter, a lowercase letter,
a digit and a special character. The rule is written once, in
`validation/PasswordRules.java`, and is used by both register and reset-password.
The frontend shows the same rule as a live checklist.

### Email verification
1. `POST /api/auth/register` creates the account and emails a link. It does **not** log the user in.
2. The user clicks the link, which opens the frontend page that calls `GET /api/auth/verify-email?token=...`.
3. Until then, `POST /api/auth/login` answers `403` with `"code": "EMAIL_NOT_VERIFIED"`.

Users who existed before this feature was added are marked as verified automatically.

### Forgot / reset password
1. `POST /api/auth/forgot-password` with `{"email": "..."}` always gives the same answer, whether or not the email is registered.
2. `POST /api/auth/reset-password` with `{"token": "...", "newPassword": "..."}` sets the new password.

### Tokens
Each emailed token is 32 random bytes. Only its **SHA-256 hash** is stored in the `auth_tokens` table.
An email verification link is valid for **24 hours**, a reset link for **30 minutes**, and each link works **once**.

### Auth endpoints

| Method | URL | Purpose |
|--------|-----|---------|
| POST | `/api/auth/register` | Create an account and send the verification email |
| GET | `/api/auth/verify-email?token=...` | Verify the email address |
| POST | `/api/auth/resend-verification` | Send a new verification link (`{"email": "..."}`) |
| POST | `/api/auth/login` | Log in (verified users only) |
| POST | `/api/auth/forgot-password` | Ask for a reset link (`{"email": "..."}`) |
| POST | `/api/auth/reset-password` | Choose a new password |

## Places and map pins

Incidents, missing persons and sightings are located in two ways:

* **A place in words (required for a new report):** `locationText` on incidents and sightings, `lastSeenPlace`
  on missing persons (up to 200 characters, "Village, area or landmark"). It is returned by the API and shown
  in the popups and cards.
* **A map pin (optional):** `latitude` and `longitude` (`lastSeenLatitude` / `lastSeenLongitude` for missing persons).
  If given, it must be inside Limpopo (`validation/LimpopoBounds.java`), otherwise the API answers `400`.
  A report with text but no pin is saved as it is.

The new columns (`location_text`, `last_seen_place`) are **nullable**, so reports saved before this change still work
(their text is `null`).

## Trusted contacts and SOS

**Safety rule:** SOS emails the user's **trusted contacts only**. It never contacts the police or an
ambulance, and no message or screen says that help is "on the way". Every SOS screen shows
"Also call 10111 or 112".

### Trusted contacts
A logged-in user can have up to **5** contacts: name, relationship (partner, parent, sibling, friend,
neighbour, other), South African cell number and email. Cell numbers are checked by
`validation/PhoneRules.java` (for example `082 123 4567` or `+27 82 123 4567`) and stored as `+27821234567`.

Every `/api/contacts` endpoint only works on the contacts of the logged-in user. A contact is always
looked up together with its owner, so another user's contact answers `404 Not found`.

When a contact is added, they get an email "*name* added you as a trusted contact on SafeLink Limpopo"
with a link that removes them (`/remove-contact?token=...`). Like the other tokens, only the
**SHA-256 hash** of the link secret is stored (`trusted_contacts.remove_token_hash`).

### SOS
`POST /api/sos` with `{"latitude": ..., "longitude": ..., "message": "..."}` (all optional; latitude and
longitude go together). The backend emails **every** trusted contact: who sent it, the time, the message
and, if a location was shared, a `https://www.google.com/maps?q=lat,lng` link. The answer lists who was
emailed and who could not be reached, so the user is told clearly. If no contact could be emailed the
answer is an error (`502`).

* A user can send **3 SOS per hour** (`app.sos.max-per-hour`); more answers `429`.
* Each SOS is recorded in `sos_events` (user, time, how many were emailed, and the location only if it was shared).
  The message is not stored.
* Deleting the SOS history removes the records and their locations. The last hour's records are kept
  (without location) because the hourly limit needs them, otherwise deleting the history would switch the limit off.

### Share my location
`POST /api/share-location` with `{"latitude", "longitude", "contactIds": [...]}` emails a map link once
to the chosen contacts. It is one message: no tracking, and the location is **not stored**.

### Free fallbacks (SMS and WhatsApp)
For each contact the frontend also offers **Send by SMS** (`sms:` link) and **Send by WhatsApp**
(`https://wa.me/<number>?text=...`) buttons with the message and map link already filled in. The user
taps send in their own phone app. **Future work:** sending SMS automatically needs a paid SMS gateway
(for example Twilio or Clickatell), so it is not included.

### Trusted contacts and SOS endpoints

| Method | URL | Purpose |
|--------|-----|---------|
| GET | `/api/contacts` | My contacts |
| POST | `/api/contacts` | Add a contact (max 5) and email them |
| GET / PUT / DELETE | `/api/contacts/{id}` | Read, change or delete one of my contacts |
| POST | `/api/contacts/remove-me?token=...` | Public: the contact removes themselves from their email link |
| POST | `/api/sos` | Send SOS to my trusted contacts |
| GET | `/api/sos` | My SOS history |
| DELETE | `/api/sos` | Delete my SOS history |
| POST | `/api/share-location` | One-time location email to chosen contacts |

### Development without email
If `MAIL_HOST` is not set (see below) these emails are not sent: a `DEV ONLY - would be emailed to ...`
line is written to the log instead, and the SOS is treated as sent.

## Email settings

Emails are sent with Spring Mail. The settings are read from **environment variables**, so no
password is ever stored in the code or in git.

| Variable | Meaning | Example |
|----------|---------|---------|
| `MAIL_HOST` | SMTP server | `smtp.gmail.com` |
| `MAIL_PORT` | SMTP port (default `587`) | `587` |
| `MAIL_USERNAME` | The sending address | `yourname@gmail.com` |
| `MAIL_PASSWORD` | The mail password (for Gmail: an App Password) | `abcd efgh ijkl mnop` |
| `APP_BASE_URL` | Where the frontend runs (default `http://localhost:5173`) | `http://localhost:5173` |

### If the settings are NOT set
The app still works. No email is sent. Instead the link is written to the console log:

```
INFO ... EmailService : DEV ONLY - would be emailed to someone@example.com: "Verify your SafeLink Limpopo email" -> http://localhost:5173/verify-email?token=...
```

Copy that link into the browser. This is only for development. Passwords are never logged.

### Using Gmail
Gmail does not accept your normal password here. Use an **App Password**:

1. Turn on 2-Step Verification for the Google account (myaccount.google.com, Security).
2. Open myaccount.google.com/apppasswords and create an App Password (any name, for example "SafeLink").
3. Google shows a 16-character password. Use it as `MAIL_PASSWORD` (spaces do not matter).

Then set the variables and start the app from the same window (PowerShell):

```powershell
$env:MAIL_HOST = "smtp.gmail.com"
$env:MAIL_PORT = "587"
$env:MAIL_USERNAME = "yourname@gmail.com"
$env:MAIL_PASSWORD = "your-16-character-app-password"
.\mvnw.cmd spring-boot:run
```

Using NetBeans? Environment variables must exist before NetBeans starts: set them in
Windows (search "Edit environment variables for your account"), then restart NetBeans.

Never commit these values. The automated tests replace the email service with a mock, so
running the tests never sends a real email, even if these variables are set.

## Deploy

> **Student project demo.** `ddl-auto=update` (below) and the open sign-up are for a demo only.
> Do not put real personal details in a deployed copy.

### Environment variables
Every setting is read from an environment variable. If it is not set, a default for **local development**
is used (see `src/main/resources/application.properties`). No real password or secret is stored in the code.

| Variable | Meaning | Local default |
|----------|---------|---------------|
| `DB_URL` | JDBC address of PostgreSQL. For a hosted database end it with `?sslmode=require` | `jdbc:postgresql://localhost:5432/safelink` |
| `DB_USERNAME` | Database user | `postgres` |
| `DB_PASSWORD` | Database password | `postgres` (set your own for local development) |
| `JWT_SECRET` | Key that signs login tokens, **at least 32 characters**. Use a long random text | a dev-only text |
| `CORS_ORIGINS` | Websites allowed to call the API, separated by commas, e.g. `https://my-app.netlify.app,http://localhost:5173` | `http://localhost:5173` |
| `APP_BASE_URL` | Address of the frontend, used in email links | `http://localhost:5173` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | Email (see "Email settings" above). Without `MAIL_HOST` no email is sent | empty |
| `DDL_AUTO` | Hibernate `ddl-auto` value. **Set to `validate` on Render** (see below) | `update` |
| `PORT` | Port the server listens on (hosts set this for you) | `8080` |
| `SAFELINK_DEV_SHOW_LINKS` | Development only: `true` writes the email links to the log when there is no mail server. **Keep it `false` when deployed**, a link contains a secret token | `false` |
| `HIKARI_MINIMUM_IDLE` | HikariCP connections kept open at rest (see "Startup speed on Render" below) | `1` |
| `HIKARI_MAXIMUM_POOL_SIZE` | HikariCP max pool size | `5` |
| `HIKARI_CONNECTION_TIMEOUT` | HikariCP connection-acquire timeout in ms | `10000` |

Local development: set `DB_PASSWORD` to your own PostgreSQL password before running or testing
(PowerShell: `$env:DB_PASSWORD = "your-password"`, or set it in Windows environment variables).

### PostGIS
The database must have the PostGIS extension. Run this once on the (empty) database, before the first start:

```sql
CREATE EXTENSION IF NOT EXISTS postgis;
```

### `ddl-auto=update` is for demo only
With `DDL_AUTO=update` Hibernate creates and changes the tables by itself when the app starts. That is handy
for a demo, but a real system should use reviewed database migrations (for example Flyway) and `DDL_AUTO=validate`.

### Startup speed on Render
Render's free tier fails a deploy if the app doesn't open its port quickly enough. Two settings matter here,
and both already default to values that keep local development working as before while a slow host can
override them:

* **`DDL_AUTO=validate`** — once the schema in the hosted database is correct, set the `DDL_AUTO` environment
  variable to `validate` on Render. `update` makes Hibernate compare *and alter* every table over the network
  on each boot, which is slow against a hosted database (e.g. Neon); `validate` only checks the schema matches,
  with no alter statements, and is much faster. Local development is unaffected: it keeps defaulting to
  `update` unless you set `DDL_AUTO` yourself.
* **HikariCP pool size** — the connection pool defaults to opening only 1 idle connection at startup
  (`HIKARI_MINIMUM_IDLE`, default `1`) instead of Hikari's normal default of one-per-`maximum-pool-size`, so
  the app isn't waiting on a burst of connections to a possibly cold-starting free-tier database before it
  can report itself as up. Raise `HIKARI_MINIMUM_IDLE` / `HIKARI_MAXIMUM_POOL_SIZE` if the app later needs more
  concurrent database traffic than a small demo does.

### Docker and health check
```
docker build -t safelink-limpopo .
docker run -p 8080:8080 -e DB_URL=... -e DB_USERNAME=... -e DB_PASSWORD=... -e JWT_SECRET=... -e CORS_ORIGINS=... safelink-limpopo
```
The image is built in two stages (JDK builds the jar, a small JRE runs it) and starts Java with
`-XX:MaxRAMPercentage=70`, so it fits in a 512 MB container. `GET /api/health` is public and answers
`{"status":"UP"}`; use it as the health check path of your host.

### Who may delete
Deleting incidents, missing person cases and sightings (`DELETE` on `/api/incidents/**` and
`/api/missing-persons/**`) is **ADMIN only**. This is enforced on the server in `SecurityConfig`, not only by hiding buttons.
