# DevAccess

**Make web accessibility issues easier to find, understand, and fix.**

DevAccess is an accessibility-scanning application for developers and software quality engineers. It combines an authenticated web application with a browser-based analysis service that runs automated accessibility checks against websites. Its purpose is to turn scan output into findings that developers can investigate, prioritise, and remediate.

> **Important:** Automated scanning is a starting point, not proof of WCAG conformance or legal compliance. Automated tools cannot detect every accessibility barrier. Manual keyboard, screen-reader, visual, and user testing remain necessary.

## What DevAccess does

- **Website scanning:** Submit an HTTP or HTTPS URL for a browser-based accessibility scan.
- **Accessibility findings:** Review structured issues returned by the scanner.
- **Scan history:** Keep and revisit scans associated with the signed-in account.
- **AI-assisted explanations:** Request an explanation of a finding, its potential user impact, and possible remediation through Google Gemini. When this feature is used, the selected finding metadata and the affected HTML snippet/element target from the scan are sent to Google's Gemini API to generate the explanation. Do not request AI explanations for pages containing sensitive or confidential information unless you are authorised to share that content with the configured AI provider.
- **Developer guidance:** Get suggested fixes, code examples, and verification guidance alongside findings.
- **Account security:** Use server-side authentication, session-based login, CSRF protection, password hashing, and email verification.

**Age eligibility:** DevAccess is exclusively for people aged 18 or older. Registration checks the date of birth supplied, but does not retain the date of birth; the account stores only an `18+` eligibility category. This is a self-declared date-of-birth check, not independent identity or age verification. Legacy accounts recorded as `13-15` or `16-17` cannot sign in under the adult-only policy. Their records are retained; because their exact dates of birth were not stored, anyone who has since turned 18 will need a manual eligibility review before access can be restored.

The analysis service uses Playwright and Chromium to run [axe-core](https://github.com/dequelabs/axe-core).

## Project structure

| Directory | Purpose |
| --- | --- |
| `frontend/` | React application built with Vite |
| `backend/` | Java and Spring Boot API, authentication, scan records, and AI explanations |
| `analysis-service/` | Python and FastAPI service that runs Playwright, Chromium, and axe-core |
| `analysis-proxy/` | Squid proxy configuration for restricting scanner network access |

## Architecture

1. The React frontend communicates with the Spring Boot backend.
2. The backend handles authentication and scan records in PostgreSQL, and requests scans from the analysis service.
3. The analysis service starts a separate worker process. Playwright opens the target in Chromium and runs axe-core.
4. Browser traffic is configured to use Squid as an outbound proxy rather than allowing unrestricted direct internet access.
5. The backend stores scan findings and can call Gemini to prepare an explanation for an individual finding.

### Scanner security

The current implementation includes multiple SSRF risk-reduction measures:

- URL validation accepts HTTP and HTTPS, rejects embedded credentials, rejects localhost names, and blocks literal private or reserved IP addresses.
- Browser requests are checked and browser service workers are disabled.
- Squid applies destination restrictions intended to prevent access to private, reserved, and cloud metadata destinations.
- Scan work runs in a separate process with a configurable concurrency limit and execution timeout.
- A separate, local-only integration harness was used to test an internal scanner network and a proxy with controlled egress. Its Compose files are not included in this repository and are not a production deployment configuration.

These controls reduce risk; they are not a guarantee against every possible SSRF, DNS, browser, or network edge case. Treat the scanner as security-sensitive infrastructure. Continue testing its network controls and do not expose it directly to untrusted networks.

## Technology stack

- **Frontend:** React, React Router, Vite
- **Backend:** Java 21, Spring Boot, Spring Security, Spring Data JPA, PostgreSQL, Flyway
- **Analysis:** Python 3.11, FastAPI, Playwright, Chromium, axe-core
- **Outbound proxy:** Squid
- **AI explanations:** Google Gemini API

## Prerequisites

Install the tools for the components you intend to run:

- Git
- Java 21
- PostgreSQL 16
- Node.js 22 (used by the frontend and to install the analysis service's axe-core dependency)
- Python 3.11

The repository currently provides component-level development and test instructions. It does **not** yet provide a complete one-command deployment of the frontend, backend, database, analysis service, and proxy.

## Configuration

Never commit real passwords, API keys, SMTP app passwords, or other secrets. Supply credentials through environment variables or a local, untracked environment file.

### Backend configuration

The backend reads these environment variables:

| Variable | Purpose |
| --- | --- |
| `DB_PASSWORD` | Password for the configured PostgreSQL user; required to run the backend and backend tests. |
| `GEMINI_API_KEY` | Google Gemini API key for live AI explanations. |
| `GMAIL_USERNAME` | SMTP account used for verification email. |
| `GMAIL_APP_PASSWORD` | SMTP app password used for verification email. |
| `EMAIL_ENABLED` | Enables email delivery when set to `true`; defaults to `false`. |
| `FRONTEND_BASE_URL` | Base URL used for frontend links in verification email; defaults to `http://localhost:5173`. |

**Important — email verification:** New accounts are not allowed to sign in until their email address is verified. Outgoing email is disabled by default (`EMAIL_ENABLED=false`). To make registration usable outside the development profile, set `EMAIL_ENABLED=true` and configure `GMAIL_USERNAME` and `GMAIL_APP_PASSWORD`. Users can request a new verification email from the sign-in page; requests use a generic response and a 60-second per-account cooldown. The development profile can log verification links when explicitly activated; do not use the development profile in production.

The default Spring configuration expects PostgreSQL at `localhost:5432`, database `devaccess`, and user `devaccess_user`. The test profile connects to a separate database named `devaccess_test`. Create the database(s) and user locally before running the backend or backend tests.

Flyway manages schema migrations. Hibernate is configured to validate the schema rather than create or update it automatically.

Run the backend:

```bash
cd backend
./mvnw spring-boot:run
```

On Windows Git Bash, use `bash ./mvnw spring-boot:run` if needed.

### Frontend

The frontend defaults to the backend API at `http://localhost:8080`. Override it with `VITE_API_BASE_URL` when necessary.

```bash
cd frontend
npm ci
npm run dev
```

The Vite development server runs at `http://localhost:5173`. The backend's current CORS configuration allows that origin; update the backend CORS configuration deliberately when using a different origin.

Useful frontend checks:

```bash
npm run lint
npm run build
```

### Analysis service and proxy

The analysis service requires `ANALYSIS_PROXY_URL`. A scan fails when the proxy is not configured. Do not remove this requirement simply to make local scans work. For a live local scan, configure a controlled proxy and network boundary before starting the service; do not expose the scanner directly to an untrusted network.

Install its Python dependencies and the axe-core package:

```bash
cd analysis-service
python -m pip install -r requirements.txt
npm ci --omit=dev
python -m playwright install --with-deps chromium
```

Set `ANALYSIS_PROXY_URL` to the address of your configured proxy before starting the service:

```bash
uvicorn main:app --host 127.0.0.1 --port 8000
```

The scanner is designed to require a proxy. A basic local proxy setting is not, by itself, a substitute for a properly restricted network boundary.

## Running tests

### Backend

Backend tests use the Spring `test` profile and a separate PostgreSQL database named `devaccess_test`. Set `DB_PASSWORD` in your shell before running the tests. The test profile uses a placeholder Gemini key, so a live Gemini API key is not required.

```bash
cd backend
./mvnw -q test
```

On Windows Git Bash:

```bash
cd backend
read -s -p "PostgreSQL test-database password: " DB_PASSWORD
echo
export DB_PASSWORD
bash ./mvnw -q test
```

### Analysis service

Run the analysis-service unit tests:

```bash
cd analysis-service
python -m pytest -p no:cacheprovider -q
```

### Frontend

```bash
cd frontend
npm ci
npm run lint
npm run build
```

The frontend lint command may report non-blocking warnings; resolve warnings as part of normal maintenance.

## API overview

The Spring Boot API defaults to `http://localhost:8080`.

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/api/auth/csrf` | Initialise CSRF protection |
| `POST` | `/api/auth/register` | Register an account |
| `POST` | `/api/auth/login` | Sign in |
| `POST` | `/api/auth/resend-verification` | Request a fresh verification email for an unverified account |
| `GET` | `/api/auth/me` | Get the current account |
| `POST` | `/api/auth/verify-email?token=…` | Verify an email address |
| `POST` | `/api/auth/logout` | Sign out |
| `POST` | `/api/scans` | Create a scan |
| `GET` | `/api/scans` | List the signed-in user's scan history |
| `GET` | `/api/scans/{id}` | Get a scan |
| `POST` | `/api/scans/{scanId}/findings/explanation` | Request an AI explanation for a finding |

Protected routes require an authenticated session. The frontend uses cookie credentials and obtains a CSRF token before state-changing requests.

## Data handling and privacy

Scan results, including affected HTML snippets and element selectors returned by axe-core, are stored with the signed-in user's scan record in the configured PostgreSQL database. When a user explicitly requests an AI explanation, DevAccess sends the selected finding's rule details and affected HTML/target data to the Google Gemini API. Configure and review the applicable Google API terms and privacy documentation before enabling this feature for sensitive workloads. Do not submit confidential or personal data to the scanner or AI provider unless you have the necessary rights and approvals. Keep database backups and access controls appropriate for the data collected.

The application also uses the configured SMTP provider to send verification emails when email delivery is enabled. The backend stores a hash of the verification token, rather than the raw token. Verification links expire after 30 minutes. The resend endpoint returns the same response for unknown, verified, and unverified addresses to avoid disclosing account existence; a 60-second cooldown is applied to each account.

## Accessibility and responsible use

DevAccess helps identify and explain potential accessibility issues. It does not certify websites. A successful scan only reflects the automated rules evaluated for the page state that was tested; it does not prove that a whole site conforms to WCAG or meets a legal requirement.

Only scan websites you own or are authorised to test. Be considerate of target services and avoid excessive or disruptive traffic.

## Contributing

Bug reports, suggestions, and focused pull requests are welcome.

1. Describe the problem or improvement and its user impact.
2. Keep changes focused and add or update tests where practical.
3. Run the relevant backend, analysis-service, and frontend checks.
4. Never commit secrets, real user data, production credentials, or sensitive target information.

For security vulnerabilities, contact the repository maintainer privately rather than publishing exploit details in a public issue.

## Licence

DevAccess is distributed under the [MIT License](LICENSE). Third-party dependencies and external assets remain subject to their respective licences and terms.
