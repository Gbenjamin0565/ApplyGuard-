# AI & Document Extraction Pipeline — ApplyGuard

This document explains how **ApplyGuard** extracts text from uploaded PDFs and images, sends structured context to **Google Gemini AI**, and falls back safely whenever OCR binaries, document text, or the Gemini API are unavailable.

---

## 1. Pipeline Overview

```mermaid
sequenceDiagram
    participant DS as DocumentService
    participant DES as DocumentExtractionService
    participant PDF as Apache PDFBox 3.0.3
    participant OCR as Tess4J 5.13.0 (Tesseract)
    participant DB as MySQL (documents)
    participant GS as GeminiService
    participant API as Google Gemini API

    DS->>DES: extractText(targetPath, contentType)
    alt PDF File
        DES->>PDF: Loader.loadPDF() + PDFTextStripper
        PDF-->>DES: extracted string
        alt text.trim().length() >= 30
            DES-->>DS: Return PDFBox text
        else Short or Scanned PDF (< 30 chars)
            DES->>PDF: PDFRenderer (up to 3 pages @ 200 DPI)
            DES->>OCR: tesseract.doOCR(image)
            OCR-->>DES: OCR text (or "" if unavailable)
            DES-->>DS: Return OCR text
        end
    else Image File (JPG / PNG)
        DES->>OCR: ImageIO.read() -> tesseract.doOCR()
        OCR-->>DES: OCR text (or "" if unavailable)
        DES-->>DS: Return OCR text
    end
    DS->>DB: Store document + extractedText (LONGTEXT)

    Note over GS,API: Triggered later during POST /api/analysis/{id}
    GS->>GS: Check geminiConfig.isConfigured() & non-blank text
    alt Configured & Text Present
        GS->>API: POST /{model}:generateContent (temperature=0.1, JSON mode)
        API-->>GS: JSON payload
        GS->>GS: stripMarkdownFences() & parse GeminiAnalysisResult
    else Missing Key / No Text / API Error
        GS-->>GS: Return fallback (aiSuccess=false + warning)
    end
```

---

## 2. Document Text Extraction (`DocumentExtractionService`)

Located at `backend/src/main/java/com/applyguard/ai/document/DocumentExtractionService.java`.

### Configuration Properties
- `applyguard.ocr.enabled` (default: `true`)
- `applyguard.ocr.tessdata-path` (mapped from `TESSDATA_PREFIX`, default: empty)

### Decision Flowchart

```mermaid
flowchart TD
    IN["extractText(filePath, contentType)"] --> EX{"File exists?"}
    EX -->|No| RET0["Return ''"]
    EX -->|Yes| KIND{"PDF or Image?"}
    KIND -->|PDF| PB["Load with Loader.loadPDF()<br/>Run PDFTextStripper.getText()"]
    PB --> LEN{"Trimmed length >= 30?"}
    LEN -->|Yes| RETPB["Return trimmed PDFBox text"]
    LEN -->|No| OCR1{"ocrEnabled == true?"}
    OCR1 -->|No| RETORIG["Return raw text or ''"]
    OCR1 -->|Yes| REND["Render min(pages, 3) pages<br/>at 200 DPI (ImageType.RGB)"]
    REND --> TESS["Run Tesseract ('eng') per page"]
    TESS --> RETOCR["Return combined OCR text"]

    KIND -->|JPG/PNG| OCR2{"ocrEnabled == true?"}
    OCR2 -->|No| RET0
    OCR2 -->|Yes| IMG["ImageIO.read(file) -> runOcr(image)"]
    IMG --> RETOCR
```

### Important Safeguards
- **Native Tesseract is optional:** `runOcr()` catches `Throwable` (including `UnsatisfiedLinkError` if native Tesseract libraries are not installed on the host OS), logs an informational message, and returns `""` without failing the upload.
- **Page limit for OCR:** Scanned PDFs render at most **3 pages** at **200 DPI** to prevent memory spikes or slow uploads.
- **Docker advantage:** The project's `Dockerfile` installs `tesseract-ocr` and `tesseract-ocr-eng` and sets `TESSDATA_PREFIX=/usr/share/tesseract-ocr/4.00/tessdata`, enabling full OCR out of the box in containers.

---

## 3. Gemini AI Cross-Document Analysis (`GeminiService`)

Located at `backend/src/main/java/com/applyguard/ai/service/GeminiService.java`.

### HTTP Client & Model Configuration (`GeminiConfig`)
- **Base URL:** `https://generativelanguage.googleapis.com/v1beta/models`
- **Model:** `${GEMINI_MODEL:gemini-2.5-flash}`
- **Timeouts:** Connect timeout `10s`, Read timeout `${applyguard.gemini.timeout-seconds:45}s`
- **Generation Config sent in request body:**
  - `responseMimeType`: `"application/json"`
  - `temperature`: `0.1` (low temperature for deterministic, factual extraction/comparison)

### Prompt Engineering Details
1. **Category-Specific Verification Focus:** Each `ApplicationType` injects tailored instructions:
   - `VISA`: Passport number consistency, >6 months passport validity, name spelling, DOB, travel dates, financial sufficiency.
   - `BANK_LOAN`: Applicant name, PAN/tax ID consistency, monthly/annual income across salary slips/ITR/bank statements, employer name, loan amount alignment.
   - `EXAM`: Candidate name, DOB, parent name, roll/registration numbers, qualifying exam marks/percentage, photo/signature presence.
   - `JOB`: Candidate name, contact details, degree/graduation year consistency between form and resume/transcripts, experience dates, stated skills.
   - `SCHOLARSHIP`: Student name, institution name, academic percentage/CGPA, family income alignment with scheme cap, caste/category certificate validity, bank account details.
2. **Document Text Budget:** Each uploaded document's `extractedText` is truncated at **4,000 characters** (`... [truncated]`) before building the prompt to keep payloads bounded.
3. **Strict Output Schema Requested:**
   ```json
   {
     "missingInformation": ["string"],
     "mismatches": [
       { "field": "string", "details": "string" }
     ],
     "warnings": ["string"],
     "suggestions": ["string"],
     "verifiedDocuments": ["string"]
   }
   ```

### Graceful Fallback Modes
`GeminiService.analyzeApplication(...)` never throws an unhandled exception to break verification:

| Condition | `aiSuccess` | Warning Added | Impact on Scoring |
|---|---|---|---|
| `GEMINI_API_KEY` blank/unset | `false` | `"AI deep document analysis skipped because GEMINI_API_KEY is not configured."` | 25-point AI weight excluded from denominator |
| No documents or all `extractedText` blank | `false` | `"No readable text could be extracted from uploaded files for AI content cross-checking."` | 25-point AI weight excluded from denominator |
| Gemini HTTP timeout / 4xx / 5xx | `false` | `"AI verification service is temporarily unavailable; results reflect deterministic rule checks."` | 25-point AI weight excluded from denominator |
| Empty candidate text or invalid JSON | `false` | `"AI returned an empty analysis payload."` or `"AI response format could not be validated; fallback validation applied."` | 25-point AI weight excluded from denominator |

Because of this design, **ApplyGuard remains 100% functional even offline or without a Gemini API key**, powered by `ValidationService` and `ReadinessScoreService`.
