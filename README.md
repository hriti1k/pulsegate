# PulseGate — Shield · Doctor · Guardian · Polish

**PulseGate** is a unified full-stack developer platform with **one single login** and **four integrated modules** covering traffic protection, runtime AI debugging, fail-closed code governance, and frontend UI craft auditing:

1. **PulseGate Shield (Traffic & Uptime Protection):** Reverse Proxy (`/proxy/{projectId}`), Redis Rate Limiter (`HTTP 429`), Automatic Circuit Breaker (`CLOSED` / `OPEN` fallback), and real-time latency charts.
2. **PulseGate Doctor (Early Bug Warning & AI Fixer):** Predictive latency & error-burst anomaly scanner, Website Stability Score (`0–100`), Gemini AI (`gemini-2.5-flash`) root-cause + code fix generator, and Quick Stack-Trace Sandbox.
3. **PulseGate Guardian (AI Action Gatekeeper & Incident Memory):** Fail-closed Before/After Diff review for AI-generated fixes, Review-state rollback with before/after snapshots, Path-Traversal & Secret/API-Key Leak Scanner, Second Brain Incident Memory, GitHub Repo Inspector, and AES-256-GCM Encrypted Vault Export.
4. **PulseGate Polish (UI Slop Auditor & 9-Pass Redesign Studio):** Audits React, Tailwind, HTML/CSS code or live URLs for AI UI slop (purple/neon glows, emoji clutter, arbitrary spacing, shouty copy), computes a **UI Craft Score (0–100)**, generates a clean 9-pass redesign with sandboxed HTML Before/After preview, and sends UI patches directly to Guardian for approval.

---

## Quick Start in VS Code

### Mode A: Instant Demo Mode (Zero External DB/Redis Needed)
1. Open the `pulsegate` folder in **VS Code** (install *Extension Pack for Java* if prompted).
2. Open the VS Code terminal (`Ctrl + ~`) and start the React frontend:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
3. Open **Run and Debug (`Ctrl + Shift + D`)**, select **"PulseGate Backend (Instant Demo - Zero DB Setup)"**, and press **F5** (or run `PulseGateApplication.java`).
4. Open `http://localhost:5173`, click **Auto-Fill Demo**, register a project, and test all 4 tools! Use a unique email; the default approved host is jsonplaceholder.typicode.com.

### Mode B: Full Production Stack (PostgreSQL + Redis)
1. Start PostgreSQL and Redis:
   ```bash
   docker-compose up -d
   ```
2. Optional: Set `GEMINI_API_KEY` in your environment for live Gemini AI root-cause diagnosis and 9-pass UI redesigns.
3. In VS Code **Run and Debug**, select **"PulseGate Backend (PostgreSQL + Redis)"** and press **F5**.

## Hosted demo
See [DEPLOYMENT.md](DEPLOYMENT.md) for the Vercel + Docker backend setup, environment variables, smoke tests and limitations. For non-demo profiles set JWT_SECRET to a random value of at least 32 bytes. Guardian approval/rollback is a review workflow, not automatic modification of external repositories. The HTML preview is static and sandboxed. Default outbound host is jsonplaceholder.typicode.com; approve additional trusted HTTPS hosts via OUTBOUND_ALLOWED_HOSTS.

## Workspace update
Three saved themes (Graphite Blue, Minimal Light, Obsidian Silver), persistent email/password login, project-specific healing preferences, automatic alert diagnosis and fix history. See [HEALING.md](HEALING.md) for the separate authorized repository worker and its safety limits. Local demo data uses `backend/data/`; hosted persistence requires PostgreSQL. Google login intentionally deferred.

## Automatic website monitoring update
Register an authorized public HTTPS URL and the backend schedules read-only health checks automatically. Shield now separates website response latency, sampled availability, TLS expiry and health history from real gateway traffic. See [MONITORING.md](MONITORING.md) for setup, safe-use limits and local data migration. The gateway still requires an operator-approved host and integration. Google login remains deferred.
