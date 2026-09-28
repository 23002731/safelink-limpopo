# SafeLink Limpopo - Backend

Community safety and incident response API for Limpopo, South Africa.
Spring Boot 4.1.1, Java 21, PostgreSQL 16 + PostGIS, Spring Security + JWT.

> This README is being written in stages. The full setup guide, endpoint list and
> architecture section come later. For now it covers the account emails.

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
