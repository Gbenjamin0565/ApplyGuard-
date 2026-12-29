# ApplyGuard – AI-Powered Multi-Purpose Application Rejection Prevention System

> **Tagline:** *"Don't Get Rejected. Get Verified Before You Apply."*

ApplyGuard is a full-stack pre-submission verification platform supporting **Visa**, **Bank Loan**, **Exam**, **Job**, and **Scholarship** applications. It combines **Apache PDFBox 3.x** text extraction (with optional **Tesseract OCR** via Tess4J), **Google Gemini AI** cross-document analysis, and a deterministic **Java Rule Engine** backed by **MySQL 8** to detect missing documents, field omissions, cross-document mismatches, and rejection risks before final submission.

> **Important Disclaimer:** ApplyGuard provides pre-submission completeness and consistency checks as guidance. It does **not** guarantee approval or replace official decisions by embassies, banks, exam boards, employers, or scholarship authorities.

---

## Documentation Index

- **[Complete Execution Guide (`docs/EXECUTION_GUIDE.md`)](docs/EXECUTION_GUIDE.md)** — Step-by-step instructions to test, launch (Docker or local MySQL + Maven + Frontend), smoke-test APIs, and walk through the full UI flow.
- **[Complete Project Guide & Presentation Walkthrough (`docs/PROJECT_GUIDE.md`)](docs/PROJECT_GUIDE.md)** — Plain-language overview, end-to-end walkthrough, worked scoring example, 2-minute demo script, and Viva/interview Q&A.
- **[System Architecture (`docs/ARCHITECTURE.md`)](docs/ARCHITECTURE.md)** — Layered architecture diagram, complete Java package/class inventory, security controls, and deployment topology.
- **[REST API Reference (`docs/API_REFERENCE.md`)](docs/API_REFERENCE.md)** — All 7 endpoints, request/response JSON schemas, multipart upload rules, and `ErrorResponse` codes.
- **[Database Schema & Scoring Engine (`docs/DATABASE_AND_SCORING.md`)](docs/DATABASE_AND_SCORING.md)** — MySQL ER diagram, enums, category rules matrix, weights, and `ReadinessScoreService` decision flowchart.
- **[AI & Document Extraction Pipeline (`docs/AI_AND_OCR_PIPELINE.md`)](docs/AI_AND_OCR_PIPELINE.md)** — Apache PDFBox 3.0.3 + Tess4J OCR extraction pipeline, Gemini 2.5 Flash prompt engineering, and graceful fallback modes.
- **[Frontend Guide (`docs/FRONTEND_GUIDE.md`)](docs/FRONTEND_GUIDE.md)** — Multi-page HTML/JS flow, `sessionStorage` state, score/status styling, and print-ready PDF report design.
- **[Setup, Testing & Deployment (`docs/SETUP_AND_DEPLOYMENT.md`)](docs/SETUP_AND_DEPLOYMENT.md)** — Local MySQL + Maven setup, JDK 24–26 test flag, Docker Compose, Render deployment, and troubleshooting.
- **[Project Blueprint (`ApplyGuard_Project_Blueprint.md`)](ApplyGuard_Project_Blueprint.md)** — Original architecture & integration specification.

---

## High-Level Architecture

```mermaid
flowchart TB
    subgraph Client["Frontend (HTML5 / Bootstrap 5 / Vanilla ES6 JS)"]
        UI["index.html → application.html → upload.html → dashboard.html → report.html"]
    end

    subgraph Backend["Spring Boot 3.3.5 REST API (Java 17+)"]
        AC["ApplicationController<br/>/api/applications"]
        DC["DocumentController<br/>/api/documents"]
        ANC["AnalysisController<br/>/api/analysis"]

        AS["ApplicationService"]
        DS["DocumentService"]
        ANS["AnalysisService"]

        DES["DocumentExtractionService<br/>(PDFBox 3.0.3 + Tess4J OCR)"]
        GS["GeminiService<br/>(Gemini 2.5 Flash REST)"]
        VS["ValidationService<br/>(Deterministic Category Rules)"]
        RSS["ReadinessScoreService<br/>(Weighted Score & Status)"]
        RS["ReportService<br/>(Canonical AnalysisResponse)"]
    end

    subgraph Storage["Persistence & External Services"]
        DB[("MySQL 8<br/>applyguard_db")]
        FS[("Private Disk Storage<br/>UPLOAD_DIR/app_{id}/")]
        GEMINI["Google Gemini API<br/>generativelanguage.googleapis.com"]
    end

    UI -->|REST JSON| AC
    UI -->|Multipart Upload| DC
    UI -->|REST JSON| ANC
    AC --> AS --> DB
    DC --> DS --> FS
    DS --> DES
    DS --> DB
    ANC --> ANS
    ANS --> GS --> GEMINI
    ANS --> VS
    ANS --> RSS
    ANS --> RS
    ANS --> DB
```

---

## End-to-End Verification Flow

```mermaid
sequenceDiagram
    actor User
    participant FE as Frontend (Browser)
    participant API as Spring Boot API
    participant PDF as PDFBox / Tess4J
    participant AI as Google Gemini AI
    participant Rule as Validation & Score Engine
    participant DB as MySQL 8

    User->>FE: 1. Select category & submit form
    FE->>API: POST /api/applications
    API->>DB: Save Application (status: PENDING)
    API-->>FE: 201 Created (applicationId)

    User->>FE: 2. Upload PDF/JPG/PNG documents
    FE->>API: POST /api/documents/upload/{id}
    API->>PDF: Extract text (PDFBox, OCR fallback)
    API->>DB: Save Document metadata + extractedText
    API-->>FE: 201 Created (DocumentResponse)

    User->>FE: 3. Click "Run AI Verification Now"
    FE->>API: POST /api/analysis/{id}
    API->>AI: Cross-check form data vs document text
    AI-->>API: JSON (mismatches, missingInfo, warnings, suggestions)
    API->>Rule: Run deterministic rules + weighted score
    API->>DB: Persist VerificationResults, score & status
    API-->>FE: 200 OK (AnalysisResponse)

    User->>FE: 4. Review dashboard & print/save report
```

---

## Supported Categories & Dynamic Checks

| Category | Required Form Fields | Base Required Documents | Conditional Rules |
|---|---|---|---|
| `VISA` | `passportNumber`, `destinationCountry`, `visaType` | Passport, Bank Statement | `sponsorApplicable` → Sponsorship Letter |
| `BANK_LOAN` | `loanAmount`, `annualIncome`, `employmentType` | Identity Proof, Income Proof, Bank Statement | — |
| `EXAM` | `examName`, `highestQualification`, `rollOrIdNumber` | Educational Certificate, Photograph, Signature | `categoryCertificateApplicable` → Category Certificate |
| `JOB` | `targetRole`, `highestQualification`, `yearsOfExperience` | Resume, Educational Certificate | `experienceRequired` → Experience Letter |
| `SCHOLARSHIP` | `schemeName`, `institutionName`, `bankAccountNumber` | Educational Marksheet, Bank Passbook | `incomeCertificateApplicable` → `annualFamilyIncome` + Income Certificate; `casteCertificateApplicable` → Caste Certificate |

---

## Technology Stack

| Layer | Technology |
|---|---|
| **Frontend** | HTML5, CSS3, Vanilla JavaScript (ES6), Bootstrap 5.3.3, Bootstrap Icons |
| **Backend** | Java 17+, Spring Boot 3.3.5 (Web, Validation, Data JPA) |
| **Database** | MySQL 8 (`applications`, `documents`, `verification_results`) |
| **Document Extraction** | Apache PDFBox 3.0.3, Tess4J 5.13.0 (optional Tesseract OCR fallback) |
| **AI Analysis** | Google Gemini API (`gemini-2.5-flash` via Spring `RestClient`) |
| **Testing** | JUnit 5, Mockito |
| **Deployment** | Docker, Docker Compose, Render (`deployment/render.yaml`) |

---

## Local Setup & Execution

### Prerequisites
- **Java 17+** (JDK 17–23 recommended; if running tests on JDK 24+, see test note below)
- **Maven 3.9+**
- **MySQL 8** (or Docker Desktop for Docker Compose)
- **Google Gemini API Key** *(optional — if omitted, the system gracefully falls back to deterministic rule-based verification)*

### Option A: Run with Docker Compose
1. Copy `.env.example` to `.env` and configure your values (including `GEMINI_API_KEY` if available):
   ```bash
   cp .env.example .env
   ```
2. Start MySQL 8 and the Spring Boot backend:
   ```bash
   docker-compose up --build
   ```
3. Serve the `frontend/` folder on port `5500` (e.g., VS Code Live Server or `python -m http.server 5500` inside `frontend/`) and open `http://localhost:5500`.

### Option B: Run Manually (Maven + Local MySQL 8)
1. Create the MySQL database using `deployment/mysql-init.sql`:
   ```sql
   CREATE DATABASE IF NOT EXISTS applyguard_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
2. Set environment variables (PowerShell example):
   ```powershell
   $env:DB_URL="jdbc:mysql://localhost:3306/applyguard_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="your_mysql_password"
   $env:GEMINI_API_KEY="your_gemini_api_key"   # optional
   $env:UPLOAD_DIR="./uploads"
   ```
3. Start the backend:
   ```bash
   cd backend
   mvn spring-boot:run
   ```
4. Verify backend health at `http://localhost:8080/api/applications/health`.
5. Serve `frontend/` on port `5500`:
   ```bash
   cd frontend
   python -m http.server 5500
   ```
   Open `http://localhost:5500/index.html`.

---

## Running Automated Tests

From `backend/`:
```bash
mvn test
```
> **Note for JDK 24–26 users:** Spring Boot 3.3.5 bundles ByteBuddy 1.14.19, which requires the experimental flag for Mockito inline mocks on newer JDKs:
> ```bash
> mvn test "-DargLine=-Dnet.bytebuddy.experimental=true"
> ```

---

## REST API Summary

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/applications/health` | Health check (`{"status":"UP","service":"ApplyGuard"}`) |
| `POST` | `/api/applications` | Create application (`ApplicationRequest` → `ApplicationResponse`) |
| `GET` | `/api/applications/{id}` | Fetch application details |
| `POST` | `/api/documents/upload/{applicationId}` | Upload PDF/JPG/PNG (`multipart/form-data`: `file`, `documentName`) |
| `GET` | `/api/documents/{applicationId}` | List uploaded documents for an application |
| `POST` | `/api/analysis/{applicationId}` | Run AI + Rule Engine verification and persist results |
| `GET` | `/api/analysis/{applicationId}` | Retrieve latest `AnalysisResponse` |

---

## Project Structure

```text
ApplyGuard/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/applyguard/
│       │   │   ├── ApplyGuardApplication.java
│       │   │   ├── ai/          # DocumentExtractionService, GeminiService, GeminiAnalysisResult
│       │   │   ├── config/      # CorsConfig, GeminiConfig, StorageConfig
│       │   │   ├── controller/  # ApplicationController, DocumentController, AnalysisController
│       │   │   ├── dto/         # Request, Response, ErrorResponse, MismatchDTO
│       │   │   ├── exception/   # GlobalExceptionHandler & custom exceptions
│       │   │   ├── model/       # JPA Entities & Enums
│       │   │   ├── repository/  # Spring Data JPA repositories
│       │   │   ├── service/     # Application, Document, Analysis, ReadinessScore, Report
│       │   │   └── validation/  # ValidationService (category rules & weights)
│       │   └── resources/application.properties
│       └── test/java/com/applyguard/
├── frontend/
│   ├── index.html, application.html, upload.html, dashboard.html, report.html
│   ├── css/style.css
│   └── js/ (app.js, application.js, upload.js, dashboard.js, report.js)
├── docs/
│   ├── EXECUTION_GUIDE.md
│   ├── PROJECT_GUIDE.md
│   ├── ARCHITECTURE.md
│   ├── API_REFERENCE.md
│   ├── DATABASE_AND_SCORING.md
│   ├── AI_AND_OCR_PIPELINE.md
│   ├── FRONTEND_GUIDE.md
│   └── SETUP_AND_DEPLOYMENT.md
├── deployment/
│   ├── mysql-init.sql
│   └── render.yaml
├── uploads/
├── Dockerfile
├── docker-compose.yml
├── .env.example
└── ApplyGuard_Project_Blueprint.md
```
