# Deploy PulseGate: Vercel frontend + Java backend

This is a hosted **demo**, not a production-ready multi-tenant security service. Vercel hosts the Vite frontend; it does not run this persistent Spring Boot service directly. Render is an example Docker host; confirm current free-tier availability, quotas and terms in your accounts before deploying. No service has been deployed or provisioned by this ZIP.

## 1. GitHub
Extract this ZIP. Push the contents of the `pulsegate` directory to a new GitHub repository. Do not commit `.env` files or secrets. Wait for the Build PulseGate GitHub Actions workflow to pass both jobs before going live.

## 2. Backend on Render
Create a Web Service from the same repository (Docker). Root Directory: `backend`. Dockerfile Path: `./Dockerfile`. Select Free if offered. Or use `render.yaml` with a Blueprint. Set environment variables:

- `SPRING_PROFILES_ACTIVE=cloud` for persistent PostgreSQL (configure all three database variables in section 5), or `demo` for temporary hosted demonstrations
- `JWT_SECRET`: generate a random secret (at least 32 bytes, e.g. `openssl rand -hex 32`); Blueprint generates it automatically.
- `CORS_ALLOWED_ORIGINS=https://YOUR-VERCEL-PROJECT.vercel.app` (replace with exact final frontend origin; no trailing slash; multiple origins comma-separated).
- `OUTBOUND_ALLOWED_HOSTS=jsonplaceholder.typicode.com` (comma-separated exact operator-approved HTTPS hosts; no wildcards).
- `GEMINI_API_KEY`: optional, add only in backend; if omitted, Doctor and Polish use heuristic fallback. Check provider quota and pricing separately.

Health check path: `/health`. Render supplies `PORT`. After deploy, visit the actual backend URL plus `/health` and expect `{"status":"ok"}`. Free demo may sleep and cold-start; In demo mode H2 uses a local file; data survives a local restart on the same disk, but an ephemeral hosting filesystem may be wiped on redeploy/restart. Use PostgreSQL for persistent hosted accounts, sessions and projects. Limiter/circuit state is in memory.

## 3. Vercel
Import the same GitHub repo. Framework: Vite. Root Directory: `frontend`. Install command: `npm install`. Build command: `npm run build`. Output: `dist`. Add environment variable `VITE_API_BASE_URL=https://YOUR-RENDER-SERVICE.onrender.com` (replace with actual backend URL; no trailing slash). Deploy. If Vercel chooses a different domain, update backend CORS to the exact domain and restart backend. Never place JWT_SECRET or GEMINI_API_KEY in VITE variables. Vercel provides a subdomain if available; its name is not reserved by this ZIP. Confirm Hobby terms for your intended use.

## 4. Smoke test
1. Open the Vercel URL, register with a unique email and password of at least 8 characters, log in.
2. Create a project with `https://jsonplaceholder.typicode.com` (approved demo host).
3. Run Normal Traffic and view Shield logs. For external gateway clients, send `X-PulseGate-Key` using the project API key; do not expose it publicly. Example: `curl -H 'X-PulseGate-Key: YOUR_KEY' https://YOUR-RENDER-SERVICE.onrender.com/proxy/PROJECT_UUID/posts/1`.
4. Run latency / crash simulations as the owner. Reset circuit between tests and allow rate-limit window to expire. Simulator requires both owner JWT and gateway key.
5. Run Doctor quick diagnosis, submit its proposal to Guardian, verify secret-containing proposals cannot be approved, export a snapshot.
6. Run Polish sample HTML audit and inspect preview. URL mode supports only configured approved hosts. HTML preview is sandboxed, no JS/network, uses bundled Tailwind utilities, not a React compiler.
7. Log in as a second account; verify project, doctor, guardian and polish endpoints for the first account return 404/denial.

## 5. Optional persistent cloud profile
To keep accounts/projects after restart, provision a PostgreSQL service (choose a free plan if available and verify its terms). Set `SPRING_PROFILES_ACTIVE=cloud`, `DATABASE_JDBC_URL=jdbc:postgresql://HOST:5432/DB?sslmode=require`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`. This keeps the database persistent but uses single-instance in-memory limiters and circuit breakers. For full Redis mode, omit demo/cloud profiles and configure `REDIS_URL` and the database variables. Do not put passwords in GitHub. The database schema is created via Hibernate; standalone schema.sql remains a reference.

## Known limitations
- Guardian approvals/rollback update review metadata; use stored before/after content to apply or restore manually. The separate authorized rule-based healing worker can publish a tested fix branch; Guardian itself does not modify repositories. GitHub inspector reads public metadata only. See HEALING.md.
- Email/password authentication only; Google/GitHub OAuth is not implemented in the original source or this repair.
- Proxy forwards body/query and basic content headers, not arbitrary authentication/cookies, streaming or WebSockets. HTML is downloaded to prevent script execution on gateway origin. Only approved HTTPS targets are permitted; add only operator-trusted hosts. DNS checking is defense-in-depth, not complete network isolation.
- Not a hardened public multi-user SaaS: signup throttling, global quotas, DB retention, external egress isolation, penetration testing and full end-to-end coverage remain needed. Do not use real secrets or production traffic in public demo.
- Dependency builds and live deploy require network access. See VERIFICATION.md for actual checks performed.

## Automatic website monitoring
See [MONITORING.md](MONITORING.md). `WEBSITE_MONITOR_ENABLED=true` is the default. A sleeping free backend pauses checks; do not advertise continuous uptime monitoring on a sleeping host. Public HEAD checks do not require gateway allowlist configuration; the gateway and Polish URL fetch still do. Restrict this demo to trusted users until ownership verification, stronger abuse protection and outbound network isolation are in place. The Spring service must remain running for monitoring, independently of the Vercel frontend.
