# Setup, Testing & Deployment Guide — ApplyGuard

This guide covers everything needed to run **ApplyGuard** locally, execute automated tests, run with Docker Compose, or deploy to Render.

---

## 1. Environment Variables Reference

See `.env.example` for defaults:

| Variable | Required? | Default (`application.properties`) | Purpose |
|---|---|---|---|
| `PORT` | No | `8080` | Spring Boot HTTP port |
| `DB_URL` | Yes | `jdbc:mysql://localhost:3306/applyguard_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | MySQL 8 JDBC URL |
| `DB_USERNAME` | Yes | `root` | MySQL username |
| `DB_PASSWORD` | Yes (if DB has password) | empty | MySQL password |
| `GEMINI_API_KEY` | Optional | empty | Google Gemini API key (falls back to deterministic rules if blank) |
| `GEMINI_MODEL` | No | `gemini-2.5-flash` | Gemini model ID |
| `UPLOAD_DIR` | No | `./uploads` | Directory for private document storage |
| `TESSDATA_PREFIX` | Optional | empty | Native Tesseract `tessdata` path for OCR |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:5500,http://127.0.0.1:5500,http://localhost:8080` | Comma-separated frontend origins |

---

## 2. Local Setup (Maven + Local MySQL 8)

### Step 1: Create the MySQL Database
Run `deployment/mysql-init.sql` in MySQL 8:
```sql
CREATE DATABASE IF NOT EXISTS applyguard_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

### Step 2: Set Environment Variables & Start Backend
**Windows PowerShell:**
```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/applyguard_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
$env:GEMINI_API_KEY="your_gemini_api_key"   # optional
$env:UPLOAD_DIR="./uploads"

cd backend
mvn spring-boot:run
```

**macOS / Linux:**
```bash
export DB_URL="jdbc:mysql://localhost:3306/applyguard_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USERNAME="root"
export DB_PASSWORD="your_mysql_password"
export GEMINI_API_KEY="your_gemini_api_key" # optional
export UPLOAD_DIR="./uploads"

cd backend && mvn spring-boot:run
```

Verify the backend is running:
- Open `http://localhost:8080/api/applications/health` → `{"status":"UP","service":"ApplyGuard"}`.

### Step 3: Serve the Frontend
Serve `frontend/` on port `5500` (matching default CORS config):
- **VS Code:** Right-click `frontend/index.html` → **Open with Live Server**.
- **Python 3:**
  ```bash
  cd frontend
  python -m http.server 5500
  ```
Open `http://localhost:5500/index.html`.

---

## 3. Running with Docker Compose

1. Copy `.env.example` to `.env`:
   ```bash
   cp .env.example .env
   ```
2. Edit `.env` to set `GEMINI_API_KEY` (optional) and database credentials.
3. Build and start MySQL 8 + Spring Boot (with Tesseract OCR included):
   ```bash
   docker-compose up --build
   ```
4. Serve `frontend/` on port `5500` and open `http://localhost:5500/index.html`.

---

## 4. Running Automated Tests

```bash
cd backend
mvn test
```

### JDK 24–26 Compatibility Note
Spring Boot `3.3.5` includes Mockito with ByteBuddy `1.14.19`, which officially supports up to Java 23. If your machine uses **JDK 24, 25, or 26**, pass the experimental ByteBuddy property:
```bash
mvn test "-DargLine=-Dnet.bytebuddy.experimental=true"
```

---

## 5. Production Deployment (Render)

`deployment/render.yaml` defines a Docker-based Render web service:
- **Health Check Path:** `/api/applications/health`
- **Persistent Disk:** `5 GB` mounted at `/var/applyguard/uploads` (so uploaded documents survive container restarts)
- **Required Secret Env Vars in Render Dashboard:** `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `GEMINI_API_KEY`, `CORS_ALLOWED_ORIGINS`
- **Frontend Production URL:** Update `DEFAULT_BACKEND_URL` in `frontend/js/app.js` (or inject `window.APPLYGUARD_API_BASE_URL`) to point to your deployed Render backend URL, and add your frontend domain to `CORS_ALLOWED_ORIGINS`.

---

## 6. Troubleshooting

| Symptom | Likely Cause | Fix |
|---|---|---|
| `Access denied for user 'root'@'localhost'` | Wrong or missing `DB_PASSWORD` | Export `DB_PASSWORD` matching your local MySQL server |
| `Unknown database 'applyguard_db'` | Database not created yet | Run `deployment/mysql-init.sql` |
| Mockito fails with `Java 26 (70) is not supported` | JDK 24–26 running ByteBuddy 1.14.19 | Run `mvn test "-DargLine=-Dnet.bytebuddy.experimental=true"` |
| CORS error in browser console | Frontend served on non-whitelisted port | Serve frontend on `localhost:5500` or add origin to `CORS_ALLOWED_ORIGINS` |
| Warning: *"AI deep document analysis skipped..."* | `GEMINI_API_KEY` not set | Expected graceful fallback; set `GEMINI_API_KEY` to enable Gemini AI |
