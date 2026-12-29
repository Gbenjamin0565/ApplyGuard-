# ApplyGuard — Complete Project Guide & Architecture Walkthrough

This guide explains **everything** about ApplyGuard—from the 30-second pitch to exact class-by-class behavior, database tables, weighted scoring math, AI integration, and a demo walkthrough—so you can easily understand the project and explain it to teammates, reviewers, or interviewers.

---

## 1. What Is ApplyGuard? (Plain-Language Overview)

Every year, thousands of high-stakes applications—**Visas, Bank Loans, Competitive Exams, Jobs, and Scholarships**—are rejected for avoidable clerical mistakes:
- Forgetting a required supporting document (e.g., an Income Certificate or Sponsorship Letter).
- Submitting a form where the **name, date of birth, or income** does not match what is printed on the uploaded PDF/scan.
- Uploading blurry/unreadable scans or leaving mandatory category fields blank.

**ApplyGuard** acts as a **pre-submission safety net**:
1. The applicant fills out a category-specific form.
2. They upload their supporting documents (PDF, JPG, PNG).
3. ApplyGuard extracts text from those documents, runs **Google Gemini AI** cross-document comparison *and* a **deterministic Java Rule Engine**, computes a **Readiness Score (0–100%)**, and shows a clear checklist of **missing documents, mismatches, warnings, and actionable fixes**—plus a printable audit report.

> **Key Product Boundary:** ApplyGuard measures completeness and consistency. It does **not** predict or guarantee official approval.

---

## 2. System Architecture

```mermaid
flowchart TB
    subgraph Browser["Frontend (Static Web App - Port 5500)"]
        P1["index.html<br/>Landing & Category Cards"]
        P2["application.html + application.js<br/>Dynamic Form Builder"]
        P3["upload.html + upload.js<br/>Drag & Drop Queue"]
        P4["dashboard.html + dashboard.js<br/>Score Gauge & Issues"]
        P5["report.html + report.js<br/>Printable Audit Report"]
        APPJS["app.js<br/>API_BASE_URL + sessionStorage"]
    end

    subgraph SpringBoot["Spring Boot 3.3.5 Backend (Port 8080)"]
        CORS["CorsConfig (/api/**)"]
        ERR["GlobalExceptionHandler (@RestControllerAdvice)"]

        subgraph Controllers["REST Controllers"]
            C1["ApplicationController<br/>/api/applications"]
            C2["DocumentController<br/>/api/documents"]
            C3["AnalysisController<br/>/api/analysis"]
        end

        subgraph Services["Core Business & Orchestration Services"]
            S1["ApplicationService"]
            S2["DocumentService"]
            S3["AnalysisService"]
            S4["ValidationService"]
            S5["ReadinessScoreService"]
            S6["ReportService"]
        end

        subgraph AIModule["AI & Document Extraction Module"]
            A1["DocumentExtractionService<br/>PDFBox 3.0.3 + Tess4J OCR"]
            A2["GeminiService<br/>RestClient + Prompt Builder"]
        end

        subgraph Repos["Spring Data JPA Repositories"]
            R1["ApplicationRepository"]
            R2["DocumentRepository"]
            R3["VerificationResultRepository"]
        end
    end

    subgraph Infra["Infrastructure & External APIs"]
        MYSQL[("MySQL 8<br/>applyguard_db")]
        DISK[("Local / Persistent Disk<br/>UPLOAD_DIR/app_{id}/UUID.ext")]
        GEMINI["Google Gemini API<br/>gemini-2.5-flash"]
    end

    Browser -->|HTTP JSON / Multipart| CORS --> Controllers
    C1 --> S1 --> R1 --> MYSQL
    C2 --> S2
    S2 --> DISK
    S2 --> A1
    S2 --> R2 --> MYSQL
    C3 --> S3
    S3 --> A2 --> GEMINI
    S3 --> S4
    S3 --> S5
    S3 --> S6
    S3 --> R1
    S3 --> R2
    S3 --> R3
```

---

## 3. Frontend Page Navigation & State Flow

```mermaid
flowchart LR
    A["index.html<br/>Click Category Card<br/>(?category=VISA|...)"] --> B["application.html<br/>Fill Core + Dynamic Fields<br/>POST /api/applications"]
    B -->|"Saves applyguard_app_id<br/>in sessionStorage"| C["upload.html?applicationId=ID<br/>Select Category & Upload Files<br/>POST /api/documents/upload/ID"]
    C -->|"Click Run AI Verification Now<br/>POST /api/analysis/ID"| D["dashboard.html?applicationId=ID<br/>View Score, Status & Issues<br/>GET /api/analysis/ID"]
    D -->|"Upload / Fix Documents"| C
    D -->|"Re-Verify Application<br/>POST /api/analysis/ID"| D
    D -->|"Full Report"| E["report.html?applicationId=ID<br/>Print / Save as PDF"]
    E -->|"Back to Dashboard"| D
```

**How the frontend talks to the backend (`frontend/js/app.js`):**
- On `localhost` or `127.0.0.1`, `API_BASE_URL` automatically resolves to `http://localhost:8080/api`.
- In production, it defaults to `https://your-deployed-backend.onrender.com/api` or can be overridden via `window.APPLYGUARD_API_BASE_URL`.
- `sessionStorage` stores `applyguard_app_id`, and URL query parameters (`?applicationId=...`) allow deep-linking across pages.

---

## 4. Database Schema (Entity-Relationship Diagram)

Hibernate (`spring.jpa.hibernate.ddl-auto=update`) automatically manages three tables in MySQL 8 (`applyguard_db`):

```mermaid
erDiagram
    APPLICATIONS ||--o{ DOCUMENTS : "has many (cascade ALL)"
    APPLICATIONS ||--o{ VERIFICATION_RESULTS : "has many (cascade ALL)"

    APPLICATIONS {
        bigint id PK "AUTO_INCREMENT"
        varchar applicant_name "NOT NULL (150)"
        varchar email "NOT NULL (150)"
        varchar phone "NULL (30)"
        varchar date_of_birth "NULL (30)"
        varchar application_type "ENUM STRING (30)"
        datetime application_date "NOT NULL"
        int readiness_score "Default 0"
        varchar status "ENUM STRING (30)"
        text details_json "Category-specific JSON"
    }

    DOCUMENTS {
        bigint id PK "AUTO_INCREMENT"
        bigint application_id FK "NOT NULL"
        varchar document_name "Logical type e.g. Passport"
        varchar file_name "Sanitized original name"
        varchar file_path "Server storage path"
        varchar content_type "MIME type"
        bigint file_size "Bytes"
        varchar verification_status "ENUM STRING (30)"
        longtext extracted_text "PDFBox / OCR output"
        datetime uploaded_at "NOT NULL"
    }

    VERIFICATION_RESULTS {
        bigint id PK "AUTO_INCREMENT"
        bigint application_id FK "NOT NULL"
        varchar issue_type "ENUM STRING (30)"
        varchar field_name "Nullable (120)"
        varchar description "NOT NULL (1000)"
        varchar correction_suggestion "Nullable (1000)"
        varchar severity "ENUM STRING (20)"
    }
```

### Enums Used in the Database
- **`ApplicationType`**: `VISA`, `BANK_LOAN`, `EXAM`, `JOB`, `SCHOLARSHIP`
- **`VerificationStatus`**: `PENDING`, `VERIFIED`, `NEEDS_CORRECTION`, `HIGH_RISK`, `FAILED`
- **`IssueType`**: `MISSING_DOCUMENT`, `DATA_MISMATCH`, `MISSING_FIELD`, `WARNING`, `ELIGIBILITY_RISK`
- **`Severity`**: `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`

---

## 5. Document Extraction & AI Verification Pipeline

When a file is uploaded (`DocumentService.uploadDocument`), it goes through strict security validation before extraction:
1. **Security & Validation**:
   - Rejects empty files or files `> 10 MB`.
   - Allows only MIME types `application/pdf`, `image/jpeg`, `image/png` and extensions `.pdf`, `.jpg`, `.jpeg`, `.png`.
   - Sanitizes filename (`[^a-zA-Z0-9._-]` → `_`), generates a random `UUID + extension` on disk, and enforces path-traversal checks (`normalize()` + `startsWith()`).
   - Stores files under `<UPLOAD_DIR>/app_<applicationId>/<uuid>.<ext>` outside any public web root.
2. **Text Extraction (`DocumentExtractionService`)**:

```mermaid
flowchart TD
    START["Uploaded File"] --> TYPE{"PDF or Image?"}
    TYPE -->|PDF| PDFBOX["Apache PDFBox 3.0.3<br/>PDFTextStripper.getText()"]
    PDFBOX --> LEN{"Extracted text<br/>length >= 30 chars?"}
    LEN -->|Yes| SAVE["Store extractedText in DB"]
    LEN -->|No| OCRCHECK{"applyguard.ocr.enabled<br/>== true?"}
    TYPE -->|JPG / PNG| OCRCHECK
    OCRCHECK -->|No| EMPTY["Store empty / minimal text"]
    OCRCHECK -->|Yes| TESS["Render up to 3 pages @ 200 DPI<br/>Run Tess4J Tesseract OCR ('eng')"]
    TESS -->|Native Tesseract available| SAVE
    TESS -->|Native Tesseract missing| CATCH["Log & safely return ''<br/>(No crash!)"]
```

3. **AI Cross-Document Verification (`GeminiService`)**:
   - Checks if `GEMINI_API_KEY` is configured and if at least one document has readable text. If not, sets `aiSuccess = false` and adds a helpful system notice warning—**never crashing**.
   - Builds a **category-tailored prompt** containing applicant form fields (`Name`, `Email`, `Phone`, `DOB`, `detailsJson`) and up to **4,000 characters per document** of extracted text.
   - Calls `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` with `temperature: 0.1` and `responseMimeType: application/json`.
   - Strips optional markdown fences, parses `missingInformation`, `mismatches`, `warnings`, `suggestions`, and `verifiedDocuments` into `GeminiAnalysisResult`.

---

## 6. Deterministic Rule Engine & Readiness Score Calculation

`ValidationService` and `ReadinessScoreService` guarantee reproducible, transparent scoring.

### How Weights Work

```mermaid
flowchart TD
    W1["1. Core Identity Check (Weight: 15)<br/>applicantName & email non-blank?<br/>Fail → CRITICAL MISSING_FIELD"] --> W2
    W2["2. Category Required Fields (Weight: 10 each)<br/>e.g. passportNumber, loanAmount, schemeName<br/>Fail → HIGH MISSING_FIELD"] --> W3
    W3["3. Category Required Documents (Weight: 15 each)<br/>Normalized substring match against uploaded docs<br/>Fail → CRITICAL MISSING_DOCUMENT"] --> W4
    W4["4. Document Legibility (Weight: 10, if docs > 0)<br/>At least 1 doc has >= 15 chars extractedText?<br/>Fail → MEDIUM WARNING"] --> W5
    W5{"5. Gemini AI ran<br/>successfully?"}
    W5 -->|Yes| W5A["Add Weight: 25<br/>Deduct 10 per DATA_MISMATCH (HIGH)<br/>Deduct 5 per missing doc detail (MEDIUM)<br/>Passed = max(0, 25 - deductions)"]
    W5 -->|No| W5B["Exclude AI weight (0 added)<br/>Record LOW System Notice warning"]
    W5A --> CALC["score = round(100 * passedWeight / totalWeight)<br/>Clamped to [0, 100]"]
    W5B --> CALC
    CALC --> STATUS{"Determine VerificationStatus"}
    STATUS -->|"score < 50 AND hasCritical"| S1["HIGH_RISK"]
    STATUS -->|"score < 50 OR hasCritical OR hasHigh OR score < 85"| S2["NEEDS_CORRECTION"]
    STATUS -->|"score >= 85 AND no CRITICAL/HIGH"| S3["VERIFIED"]
```

### Worked Example (Scholarship Application)
Suppose a student applies for a **Scholarship** with `incomeCertificateApplicable = true`:
- Core identity present: **+15 / 15**
- Required fields (`schemeName`, `institutionName`, `bankAccountNumber`, `annualFamilyIncome`): 4 × 10 = **+40 / 40**
- Required docs (`Educational Marksheet`, `Bank Passbook`, `Income Certificate`): Suppose only `Educational Marksheet` and `Bank Passbook` are uploaded → **+30 / 45** (`Income Certificate` triggers `CRITICAL MISSING_DOCUMENT`).
- Legibility check passes: **+10 / 10**
- Gemini AI succeeds and finds 1 name mismatch (`-10`): **+15 / 25**
- **Total Score**: `round(100 * (15 + 40 + 30 + 10 + 15) / (15 + 40 + 45 + 10 + 25))` = `round(100 * 110 / 135)` = **81%**.
- **Status**: `NEEDS_CORRECTION` (because `score < 85`, plus `CRITICAL` and `HIGH` issues exist).

---

## 7. Complete Category Configuration Reference

```mermaid
flowchart LR
    CAT["ApplicationType"] --> V["VISA<br/>Fields: passportNumber, destinationCountry, visaType<br/>Docs: Passport, Bank Statement<br/>If sponsorApplicable: +Sponsorship Letter"]
    CAT --> B["BANK_LOAN<br/>Fields: loanAmount, annualIncome, employmentType<br/>Docs: Identity Proof, Income Proof, Bank Statement"]
    CAT --> E["EXAM<br/>Fields: examName, highestQualification, rollOrIdNumber<br/>Docs: Educational Certificate, Photograph, Signature<br/>If categoryCertificateApplicable: +Category Certificate"]
    CAT --> J["JOB<br/>Fields: targetRole, highestQualification, yearsOfExperience<br/>Docs: Resume, Educational Certificate<br/>If experienceRequired: +Experience Letter"]
    CAT --> S["SCHOLARSHIP<br/>Fields: schemeName, institutionName, bankAccountNumber<br/>Docs: Educational Marksheet, Bank Passbook<br/>If incomeCertificateApplicable: +annualFamilyIncome, +Income Certificate<br/>If casteCertificateApplicable: +Caste Certificate"]
```

---

## 8. REST API Reference & Example Payloads

### 1. Create Application
`POST /api/applications`
```json
{
  "applicantName": "Aarav Sharma",
  "email": "aarav@example.com",
  "phone": "+91-9876543210",
  "dateOfBirth": "2002-05-14",
  "applicationType": "SCHOLARSHIP",
  "details": {
    "schemeName": "National Merit Scholarship",
    "institutionName": "IIT Madras",
    "bankAccountNumber": "30981234567",
    "annualFamilyIncome": "220000",
    "incomeCertificateApplicable": true,
    "casteCertificateApplicable": false
  }
}
```

### 2. Upload Document
`POST /api/documents/upload/{applicationId}` (`multipart/form-data`)
- `file`: Binary PDF/JPG/PNG (max 10 MB)
- `documentName`: Logical category label (e.g., `"Educational Marksheet"`)

### 3. Run / Get Analysis
`POST /api/analysis/{applicationId}` or `GET /api/analysis/{applicationId}`
```json
{
  "applicationId": 1,
  "applicationType": "SCHOLARSHIP",
  "readinessScore": 81,
  "status": "NEEDS_CORRECTION",
  "missingDocuments": ["Income Certificate"],
  "mismatches": [
    {
      "field": "Applicant Name",
      "details": "Form shows 'Aarav Sharma' while Marksheet reads 'Aarav S.'"
    }
  ],
  "missingFields": [],
  "warnings": ["Confirm certificate validity for current academic year."],
  "suggestions": [
    "Upload a clear PDF or image copy of your Income Certificate.",
    "Reconcile Applicant Name so form entries match supporting documents."
  ]
}
```

### Error Handling (`GlobalExceptionHandler`)
All errors return a structured `ErrorResponse`:
- `404 Not Found` (`ResourceNotFoundException`)
- `400 Bad Request` (`InvalidFileException`, `MethodArgumentNotValidException` with `validationErrors[]`, `IllegalArgumentException`)
- `413 Payload Too Large` (`MaxUploadSizeExceededException` > 10 MB)
- `500 Internal Server Error` (generic safe message; never leaks stack traces)

---

## 9. Blueprint vs. Implemented Code Notes

If you compare `ApplyGuard_Project_Blueprint.md` with the actual source code in `backend/` and `frontend/`, note these intentional implementation refinements:
1. **Consolidated Validation**: `RequirementProvider` and `RuleValidationService` from the blueprint are unified into `ValidationService.java`.
2. **Dedicated Report Builder**: `ReportService.java` was added to cleanly transform `VerificationResult` entities into the canonical `AnalysisResponse` DTO.
3. **Consolidated AI Service**: `AIAnalysisService` and `GeminiService` are unified into `GeminiService.java` returning `GeminiAnalysisResult`.
4. **Status Enum**: The implementation uses `PENDING`, `VERIFIED`, `NEEDS_CORRECTION`, `HIGH_RISK`, `FAILED` (mapped cleanly in `ReadinessScoreService` and `dashboard.js`).
5. **OCR Included**: `Tess4J 5.13.0` is integrated in `DocumentExtractionService.java` with graceful degradation if native Tesseract binaries are absent.

---

## 10. How to Explain & Demo ApplyGuard to Others

### 30-Second Elevator Pitch
> *"ApplyGuard is a full-stack pre-submission verification platform built with Spring Boot, MySQL, Apache PDFBox, and Google Gemini AI. Before an applicant submits a Visa, Loan, Exam, Job, or Scholarship form, ApplyGuard checks for missing required fields, missing supporting documents, and cross-document data mismatches—giving them a transparent Readiness Score and actionable fixes so they don't get rejected for avoidable errors."*

### Live 2-Minute Demo Script
1. **Landing Page (`index.html`)**: Show the 5 domain cards and highlight the disclaimer (*guidance, not approval guarantee*).
2. **Dynamic Form (`application.html`)**: Select **Scholarship**, fill in details, toggle *"Income Certificate Required?"* on, and submit → show that the backend persists it in MySQL and returns an ID.
3. **Upload (`upload.html`)**: Upload a sample **Educational Marksheet** PDF (intentionally omitting the Income Certificate or having a slight name difference). Explain how PDFBox extracts text on the backend.
4. **Dashboard (`dashboard.html`)**: Click **Run AI Verification Now** → show the Readiness Score circle, `NEEDS CORRECTION` badge, `Income Certificate` under Missing Documents, any detected mismatches, and AI suggestions.
5. **Fix & Re-Verify**: Click **Upload / Fix Documents**, upload the missing **Income Certificate**, click **Re-Verify Application**, and show the score jumping up to `VERIFIED`!
6. **Printable Report (`report.html`)**: Click **Full Report** → **Print / Save as PDF**.

### Common Q&A (Viva / Review Prep)
- **Q: What happens if the Gemini API key is missing or rate-limited?**  
  *A:* `GeminiService` catches the missing key or HTTP error and returns a graceful fallback (`aiSuccess = false`). `ValidationService` excludes the 25-point AI weight from the denominator and still completes deterministic field, document, and legibility checks without failing the user's request.
- **Q: How do you prevent file upload security vulnerabilities?**  
  *A:* `DocumentService` validates both MIME type and extension, caps file size at 10 MB, sanitizes filenames, renames files on disk using random UUIDs, verifies normalized paths against path traversal (`startsWith()`), and stores files outside the public web root.
- **Q: Why use both Java rules and Gemini AI?**  
  *A:* LLMs should not be trusted alone for strict compliance checks (like *"Is the Income Certificate uploaded?"*). Deterministic Java rules guarantee 100% reproducible completeness checks, while Gemini AI excels at unstructured semantic comparison across extracted PDF text.
