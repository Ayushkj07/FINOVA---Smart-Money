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

## 2. Render Production Deployment (Isolated Private Service)

Because Render standard web containers do not ship `clamd` or share root capabilities with arbitrary binaries:
1. Create a **Private Service** on Render using **Docker** pointing to Root Directory `clamav/` (which builds from [Dockerfile](./Dockerfile)).
2. Attach a persistent disk mounted at `/var/lib/clamav` (minimum 2 GB) so signature databases (`main.cvd`, `daily.cvd`, `bytecode.cvd`) persist across restarts and `freshclam` avoids re-downloading the full database.
3. Configure at least 2 GB RAM on the `clamav` Private Service (`clamd` signature loading requires ~1.2–1.6 GB RAM).
4. Record the internal Render Private Service hostname (e.g., `finova-clamav`) and port `3310`.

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
