# Complete Execution Guide — ApplyGuard

This step-by-step guide walks you through **building, testing, running, and verifying the entire ApplyGuard project** from scratch—whether you are running manually on Windows/macOS/Linux or using Docker Compose.

---

## Execution Flow Overview

```mermaid
flowchart TD
    START["Start Execution"] --> ENV{"Choose Run Mode"}
    ENV -->|Option A: Docker Compose| D1["Copy .env.example to .env"]
    D1 --> D2["docker-compose up --build<br/>(Starts MySQL 8 + Spring Boot :8080)"]
    D2 --> FE

    ENV -->|Option B: Local Manual Run| L1["1. Ensure MySQL 8 is running on :3306"]
    L1 --> L2["2. Run deployment/mysql-init.sql<br/>(Creates applyguard_db)"]
    L2 --> L3["3. Export DB_URL, DB_USERNAME,<br/>DB_PASSWORD, UPLOAD_DIR, GEMINI_API_KEY"]
    L3 --> L4["4. Run: cd backend && mvn spring-boot:run"]
    L4 --> HC["Verify GET /api/applications/health -> UP"]
    HC --> FE["5. Serve frontend/ on port 5500<br/>(Live Server or python -m http.server 5500)"]

    FE --> E2E["6. Open http://localhost:5500/index.html<br/>Run End-to-End Flow"]
    E2E --> TEST["Optional: Run Automated Unit Tests<br/>mvn test"]
```

---

## Step 1: Prerequisites Check

Verify the required tools are installed before starting:

| Tool | Required Version | Check Command |
|---|---|---|
| **Java JDK** | 17+ | `java -version` |
| **Apache Maven** | 3.9+ | `mvn -version` |
| **MySQL Server** | 8.0+ *(or Docker)* | `mysql --version` |
| **Python 3** *(or VS Code Live Server)* | 3.x *(for static frontend server)* | `python --version` |
| **Google Gemini API Key** | Optional | App runs in deterministic rule-engine fallback mode if omitted |

---

## Step 2: Run Automated Backend Unit Tests

Before launching the live server, verify all 6 unit tests pass:

```bash
cd backend
mvn test
```

> **Important for JDK 24 / 25 / 26 users:**  
> Spring Boot `3.3.5` bundles ByteBuddy `1.14.19`, which requires the experimental flag on JDK 24+:
> ```bash
> cd backend
> mvn test "-DargLine=-Dnet.bytebuddy.experimental=true"
> ```

**Expected Result:**
- `GeminiServiceTest`: 1 test passed
- `ApplicationServiceTest`: 2 tests passed
- `DocumentServiceTest`: 2 tests passed
- `ValidationAndScoreTest`: 1 test passed
- **Total:** `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0` → `BUILD SUCCESS`

---

## Step 3A: Execute with Docker Compose (Easiest Full Stack)

1. From the project root (`ApplyGuard/`), create `.env` from `.env.example`:
   ```bash
   cp .env.example .env
   ```
   *(PowerShell: `Copy-Item .env.example .env`)*
2. Edit `.env` and set your `DB_PASSWORD`, `DB_ROOT_PASSWORD`, and optional `GEMINI_API_KEY`.
3. Build and start both **MySQL 8** and the **Spring Boot Backend** (with Tesseract OCR pre-installed):
   ```bash
   docker-compose up --build
   ```
4. Wait until the backend logs show `Started ApplyGuardApplication`.
5. Jump to **Step 4 (Start Frontend)**.

---

## Step 3B: Execute Manually (Local MySQL 8 + Maven)

### 1. Create the MySQL Database
Confirm the MySQL service is running (on Windows: `Get-Service MySQL*`), then execute `deployment/mysql-init.sql`:
```bash
mysql -u root -p < deployment/mysql-init.sql
```
This creates `applyguard_db` with `utf8mb4` encoding. Hibernate (`spring.jpa.hibernate.ddl-auto=update`) automatically creates the `applications`, `documents`, and `verification_results` tables on startup.

### 2. Set Environment Variables
**Windows PowerShell:**
```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/applyguard_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="YOUR_MYSQL_PASSWORD"
$env:UPLOAD_DIR="./uploads"
$env:CORS_ALLOWED_ORIGINS="http://localhost:5500,http://127.0.0.1:5500,http://localhost:8080"

# Optional — omit or leave blank to use deterministic fallback mode
$env:GEMINI_API_KEY="YOUR_GEMINI_API_KEY"
```

**macOS / Linux Bash:**
```bash
export DB_URL="jdbc:mysql://localhost:3306/applyguard_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USERNAME="root"
export DB_PASSWORD="YOUR_MYSQL_PASSWORD"
export UPLOAD_DIR="./uploads"
export CORS_ALLOWED_ORIGINS="http://localhost:5500,http://127.0.0.1:5500,http://localhost:8080"

# Optional
export GEMINI_API_KEY="YOUR_GEMINI_API_KEY"
```

### 3. Start the Spring Boot Backend
```bash
cd backend
mvn spring-boot:run
```

### 4. Verify Backend Health
Open `http://localhost:8080/api/applications/health` in your browser or run:
```bash
curl http://localhost:8080/api/applications/health
```
Expected response:
```json
{"status":"UP","service":"ApplyGuard"}
```

---

## Step 4: Start the Frontend

Open a **second terminal** in the `frontend/` directory and serve it on port `5500` (so it matches `CORS_ALLOWED_ORIGINS`):

```bash
cd frontend
python -m http.server 5500
```
*(Alternatively, right-click `frontend/index.html` in VS Code and choose **Open with Live Server**.)*

Now open: **http://localhost:5500/index.html**

---

## Step 5: End-to-End Walkthrough Verification

```mermaid
sequenceDiagram
    actor User
    participant Browser as Browser (:5500)
    participant API as Backend (:8080)
    participant DB as MySQL (:3306)

    User->>Browser: 1. Click "Scholarship" on index.html
    User->>Browser: 2. Fill form & toggle Income Certificate = ON
    Browser->>API: POST /api/applications
    API->>DB: Insert row in applications
    API-->>Browser: 201 Created (id = 1)

    User->>Browser: 3. Upload Marksheet.pdf (omit Income Certificate)
    Browser->>API: POST /api/documents/upload/1
    API->>DB: Extract text (PDFBox) & insert row in documents
    API-->>Browser: 201 Created

    User->>Browser: 4. Click "Run AI Verification Now"
    Browser->>API: POST /api/analysis/1
    API->>DB: Save VerificationResults + score + status
    API-->>Browser: 200 OK (NEEDS_CORRECTION, Missing: Income Certificate)

    User->>Browser: 5. Click "Upload / Fix Documents", upload Income Certificate
    User->>Browser: 6. Click "Re-Verify Application"
    Browser->>API: POST /api/analysis/1
    API-->>Browser: 200 OK (Score improves -> VERIFIED)

    User->>Browser: 7. Click "Full Report" -> Print / Save as PDF
```

### Step-by-Step UI Checklist
1. **Landing Page (`index.html`):** Click **Scholarship** (or any of the 5 category cards).
2. **Application Form (`application.html`):**
   - Fill `Full Name`, `Email`, `Scheme Name`, `Institution Name`, and `Bank Account Number`.
   - Toggle **"Income Certificate Required by Scheme?"** ON and enter `Annual Family Income`.
   - Click **Save & Proceed to Document Upload**.
3. **Upload Page (`upload.html`):**
   - Select `Educational Marksheet` in the dropdown, drop a `.pdf` (or `.jpg`/`.png`) under 10 MB, and click **Upload Queued Files**.
   - Intentionally skip uploading `Income Certificate` first, then click **Run AI Verification Now**.
4. **Dashboard (`dashboard.html`):**
   - Confirm `Income Certificate` appears under **Missing Documents** and the status is `NEEDS CORRECTION` (or `HIGH RISK`).
   - Click **Upload / Fix Documents**, upload the missing `Income Certificate`, return and click **Re-Verify Application**.
   - Confirm the Readiness Score increases and updates to `VERIFIED` (if all fields/docs pass and no high-severity mismatches exist).
5. **Printable Report (`report.html`):**
   - Click **Full Report** → **Print / Save as PDF** (`window.print()`).

---

## Step 6: Optional API Smoke Test via PowerShell / `curl`

You can test the REST endpoints directly without opening the UI:

**1. Create Application (PowerShell):**
```powershell
$body = @{
    applicantName = "Aarav Sharma"
    email = "aarav@example.com"
    phone = "+91-9876543210"
    dateOfBirth = "2002-05-14"
    applicationType = "SCHOLARSHIP"
    details = @{
        schemeName = "National Merit Scholarship"
        institutionName = "IIT Madras"
        bankAccountNumber = "30981234567"
        annualFamilyIncome = "220000"
        incomeCertificateApplicable = $true
    }
} | ConvertTo-Json -Depth 5

$app = Invoke-RestMethod -Uri "http://localhost:8080/api/applications" -Method Post -ContentType "application/json" -Body $body
$app
```

**2. Run Analysis (PowerShell):**
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/analysis/$($app.id)" -Method Post
```

**3. Fetch Stored Analysis:**
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/analysis/$($app.id)" -Method Get
```

---

## Step 7: Common Execution Issues & Fixes

| Issue | Fix |
|---|---|
| `mvn test` fails with `Java 26 (70) is not supported` | Run `mvn test "-DargLine=-Dnet.bytebuddy.experimental=true"` |
| `Access denied for user 'root'@'localhost'` | Set `$env:DB_PASSWORD` to your actual MySQL 8 password before `mvn spring-boot:run` |
| `Unknown database 'applyguard_db'` | Execute `deployment/mysql-init.sql` in MySQL first |
| Port `8080` already in use | Set `$env:PORT="8081"` (or stop the process using 8080) and update `frontend/js/app.js` |
| Browser shows CORS error | Ensure frontend is served at `http://localhost:5500` or `http://127.0.0.1:5500`, or add your origin to `CORS_ALLOWED_ORIGINS` |
| AI warning says `GEMINI_API_KEY is not configured` | Normal fallback behavior; export `GEMINI_API_KEY` and restart backend to enable Gemini AI |
