# REST API Reference — ApplyGuard

Base URL (local): `http://localhost:8080`

All endpoints live under `/api/**` and allow CORS requests from origins configured in `applyguard.cors.allowed-origins` (default: `http://localhost:5500`, `http://127.0.0.1:5500`, `http://localhost:8080`).

---

## Endpoint Summary

| Method | Path | Controller | Description |
|---|---|---|---|
| `GET` | `/api/applications/health` | `ApplicationController` | Service health check |
| `POST` | `/api/applications` | `ApplicationController` | Create a new application |
| `GET` | `/api/applications/{id}` | `ApplicationController` | Fetch application by ID |
| `POST` | `/api/documents/upload/{applicationId}` | `DocumentController` | Upload supporting PDF/JPG/PNG |
| `GET` | `/api/documents/{applicationId}` | `DocumentController` | List uploaded documents for application |
| `POST` | `/api/analysis/{applicationId}` | `AnalysisController` | Run AI + Rule Engine verification |
| `GET` | `/api/analysis/{applicationId}` | `AnalysisController` | Fetch stored verification report |

---

## 1. Health Check

### `GET /api/applications/health`
Used locally and by `deployment/render.yaml` to verify the Spring Boot server is up.

**Response `200 OK`:**
```json
{
  "status": "UP",
  "service": "ApplyGuard"
}
```

---

## 2. Applications

### `POST /api/applications`
Creates a new application record with initial status `PENDING` and `readinessScore = 0`.

**Request Body (`ApplicationRequest`):**
| Field | Type | Constraints | Notes |
|---|---|---|---|
| `applicantName` | `string` | `@NotBlank`, max 150 chars | Trimmed before saving |
| `email` | `string` | `@NotBlank`, `@Email` | Trimmed before saving |
| `phone` | `string` | Optional, max 30 chars | Trimmed if present |
| `dateOfBirth` | `string` | Optional | ISO date string from `<input type="date">` |
| `applicationType` | `enum` | `@NotNull` | `VISA`, `BANK_LOAN`, `EXAM`, `JOB`, `SCHOLARSHIP` |
| `details` | `object` | Optional `Map<String, Object>` | Serialized to `details_json` |

**Example Request:**
```json
{
  "applicantName": "Aarav Sharma",
  "email": "aarav@example.com",
  "phone": "+91-9876543210",
  "dateOfBirth": "2002-05-14",
  "applicationType": "SCHOLARSHIP",
  "details": {
    "schemeName": "National Merit Scholarship",
    "institutionName": "Pragati Engineering College",
    "bankAccountNumber": "30981234567",
    "annualFamilyIncome": "220000",
    "incomeCertificateApplicable": true,
    "casteCertificateApplicable": false
  }
}
```

**Response `201 Created` (`ApplicationResponse`):**
```json
{
  "id": 1,
  "applicantName": "Aarav Sharma",
  "email": "aarav@example.com",
  "phone": "+91-9876543210",
  "dateOfBirth": "2002-05-14",
  "applicationType": "SCHOLARSHIP",
  "applicationDate": "2026-12-11T19:30:00",
  "readinessScore": 0,
  "status": "PENDING",
  "details": {
    "schemeName": "National Merit Scholarship",
    "institutionName": "Pragati Engineering College",
    "bankAccountNumber": "30981234567",
    "annualFamilyIncome": "220000",
    "incomeCertificateApplicable": true,
    "casteCertificateApplicable": false
  }
}
```

### `GET /api/applications/{id}`
Returns `200 OK` with `ApplicationResponse`, or `404 Not Found` if `id` does not exist.

---

## 3. Documents

### `POST /api/documents/upload/{applicationId}`
Consumes `multipart/form-data`.

**Form Fields:**
- `file` *(required)* — `MultipartFile`. Allowed MIME types: `application/pdf`, `image/jpeg`, `image/png`. Allowed extensions: `.pdf`, `.jpg`, `.jpeg`, `.png`. Max size: `10MB` (`50MB` max request size).
- `documentName` *(optional)* — Logical document label (e.g., `"Passport"`, `"Income Certificate"`). Defaults to the sanitized original filename if omitted/blank.

**Response `201 Created` (`DocumentResponse`):**
```json
{
  "id": 10,
  "applicationId": 1,
  "documentName": "Educational Marksheet",
  "fileName": "marksheet.pdf",
  "contentType": "application/pdf",
  "fileSize": 184320,
  "verificationStatus": "PENDING",
  "uploadedAt": "2026-12-11T19:31:10"
}
```
*(Note: internal disk `filePath` and raw `extractedText` are intentionally excluded from `DocumentResponse`.)*

### `GET /api/documents/{applicationId}`
Returns `200 OK` with a JSON array of `DocumentResponse` items (or `404 Not Found` if the application ID does not exist).

---

## 4. Verification & Analysis

### `POST /api/analysis/{applicationId}`
Runs (or re-runs) the full verification pipeline:
1. Deletes any previous `VerificationResult` rows for `applicationId`.
2. Calls `GeminiService.analyzeApplication(application, documents)`.
3. Runs `ValidationService.validate(application, documents, aiResult)`.
4. Calculates score and overall status via `ReadinessScoreService`.
5. Updates each `Document.verificationStatus` (`VERIFIED` if extracted text is non-blank, otherwise `NEEDS_CORRECTION`).
6. Saves new `VerificationResult` rows and updates `Application.readinessScore` and `Application.status`.
7. Returns `AnalysisResponse`.

### `GET /api/analysis/{applicationId}`
Builds and returns the latest stored `AnalysisResponse` from `Application` and its persisted `VerificationResult` records.

**Response `200 OK` (`AnalysisResponse`):**
```json
{
  "applicationId": 1,
  "applicationType": "SCHOLARSHIP",
  "readinessScore": 81,
  "status": "NEEDS_CORRECTION",
  "missingDocuments": [
    "Income Certificate"
  ],
  "mismatches": [
    {
      "field": "Applicant Name",
      "details": "Form specifies 'Aarav Sharma', while Educational Marksheet reads 'Aarav S.'"
    }
  ],
  "missingFields": [],
  "warnings": [
    "Confirm the marksheet includes the institution seal."
  ],
  "suggestions": [
    "Upload a clear PDF or image copy of your Income Certificate.",
    "Reconcile Applicant Name so form entries match supporting documents."
  ]
}
```

---

## 5. Error Format (`ErrorResponse`)

Handled globally by `GlobalExceptionHandler`:

```json
{
  "timestamp": "2026-12-11T19:35:00",
  "status": 400,
  "error": "Validation Failed",
  "message": "Application input validation failed.",
  "path": "/api/applications",
  "validationErrors": [
    "email: Invalid email format"
  ]
}
```

| Exception | HTTP Status | Error Label |
|---|---|---|
| `ResourceNotFoundException` | `404` | `Not Found` |
| `InvalidFileException` | `400` | `Invalid File` |
| `MethodArgumentNotValidException` | `400` | `Validation Failed` |
| `IllegalArgumentException` | `400` | `Bad Request` |
| `MaxUploadSizeExceededException` | `413` | `File Too Large` |
| Unhandled `Exception` | `500` | `Internal Server Error` |
