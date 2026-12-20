# FINOVA Isolated ClamAV Antivirus Service (Render & Docker Deployment)

FINOVA delegates malware scanning of all uploaded images (`JPG`, `JPEG`, `PNG`, `WEBP`) to an isolated **ClamAV daemon (`clamd`)** over TCP (`zPING`, `zVERSION`, `zINSTREAM`). The Spring Boot backend never assumes `clamd` is installed inside the main backend container and strictly blocks uploads as `SCAN_FAILED` if the scanner is unreachable.

## 1. Local Docker Compose Setup

```bash
docker compose up -d --build
```

Services started:
- `mysql`: MySQL 8 database
- `clamav`: Official `clamav/clamav:stable` container running `clamd` (TCP port `3310`) and `freshclam`
- `backend`: FINOVA backend configured with `CLAMAV_HOST=clamav`, `CLAMAV_PORT=3310`

## 2. Render Production Deployment Options

Why `SCAN_FAILED` occurs on a single-container Render web service:
1. `backend/Dockerfile` runs only OpenJDK 21 (`eclipse-temurin:21-jre`) and does not include `clamd` inside the API container.
2. ClamAV's virus signature database (`main.cvd` / `daily.cvd` / `bytecode.cvd`) requires ~1.2–1.6 GB RAM on startup, which would exceed Render Free/Starter 512 MB web container limits.

You have **two supported Render configurations**:

### Option A — Isolated ClamAV Private Service (`render.yaml`, Recommended for Paid Plans)
Use the included root `render.yaml` Blueprint:
1. Deploy `finova-clamav` as a Docker Private Service (`rootDir: clamav`, `plan: standard` with >= 2 GB RAM, persistent disk `/var/lib/clamav` 2 GB).
2. `render.yaml` wires `CLAMAV_HOST` and `CLAMAV_PORT=3310` automatically to `finova-backend`.

### Option B — Managed HTTPS Antivirus API (`CLOUDMERSIVE_API_KEY`, Works on Render Free / Starter)
If deploying `finova-backend` alone without a 2 GB+ Docker Private Service:
1. Keep `ANTIVIRUS_PROVIDER=AUTO` (or `CLOUDMERSIVE`).
2. Configure `CLOUDMERSIVE_API_KEY=<your-cloudmersive-virus-scan-key>` in Render environment variables.
3. `AntivirusScannerServiceImpl` automatically uses ClamAV first if reachable, or falls back to Cloudmersive Virus Scan API over HTTPS port 443 (`https://api.cloudmersive.com/virus/scan/file`).
4. If neither engine is reachable/configured, uploads **fail closed as `SCAN_FAILED`** (`riskScore = null`, `finalSecurityResult = UNKNOWN`) and are never sent to Gemini.

## 3. Required Backend Environment Variables (Render)

Set these on the `finova-backend` Render service:

```text
CLAMAV_ENABLED=true
CLAMAV_HOST=finova-clamav
CLAMAV_PORT=3310
CLAMAV_CONNECT_TIMEOUT_MS=5000
CLAMAV_READ_TIMEOUT_MS=15000
QUARANTINE_DIR=/var/data/quarantine
SCAN_TEMP_DIR=/var/data/scan-temp
MAX_IMAGE_SCAN_BYTES=5242880
MAX_IMAGE_WIDTH=6000
MAX_IMAGE_HEIGHT=6000
MAX_IMAGE_PIXELS=24000000
IMAGE_SCAN_RATE_LIMIT_HOUR=30
```

> **Note:** On Render Starter/Free backend instances without persistent storage, ensure `/var/data` exists (already provisioned in `backend/Dockerfile`) or set `QUARANTINE_DIR` / `SCAN_TEMP_DIR` under `/tmp/finova-quarantine` and `/tmp/finova-scan-temp` if ephemeral storage is used.

## 4. Signature Database Updates (`freshclam`)

The `clamav/clamav:stable` image automatically runs `freshclam` in daemon mode alongside `clamd` to keep signatures updated.
To verify signatures manually or trigger a reload inside the container:

```bash
freshclam
clamdscan --reload
```

FINOVA inspects `zVERSION` from `clamd` during both `/api/protection/scam-detector/scanner-status` and file scans to confirm signatures are loaded (`ClamAV x.y.z/<db-revision>/...`).

## 5. Monitoring & Failure Semantics

- **Health Endpoint:** `GET /api/protection/scam-detector/scanner-status` queries `zPING` + `zVERSION`.
- **Fail-Closed Guarantee:**
  - `MALICIOUS`: Quarantined under `QUARANTINE_DIR` with `.quarantine` extension; blocked before OCR or Gemini.
  - `SUSPICIOUS`: Blocked for MIME mismatch, corrupted headers, dimension bombs, or embedded polyglot payloads; quarantined; never sent to Gemini.
  - `SCAN_FAILED`: Returned whenever `clamd` is down, disabled, or times out. **Never treated as `CLEAN`.**
  - `CLEAN`: Only after `clamd` returns `stream: OK` and `ImageValidationService` passes & re-encodes/sanitizes the image does FINOVA forward it to Google Gemini Vision (`ScamImageAnalysisService`).
