# MADAR Unified Online Assessment Contract (V2)

> **Single Source of Truth** shared between **MADAR Desktop** (Teacher Authoring / Preview / Grading) and **MADAR Family Android** (Student Mobile Exam Experience).
>
> **Important Workspace Note:** This copy lives in the **MADAR Family Android** repository. Database migrations are managed separately by the project administrator and are **NOT** applied from this client repository.

---

## 1. Security & Privacy Rules (Mandatory)

1. **Zero Answer-Key Leakage:** Student-facing RPCs (`get_student_online_assessments_v2`, `start_student_online_assessment_v2`, `get_student_online_assessment_attempt_results_v2` before approval) **MUST NEVER** return:
   - `is_correct` inside MCQ `options`
   - `answer_key`
   - `rubric`
   - Teacher internal grading notes before approval
   Even if a staging server accidentally includes any of those keys, Family Android DTOs omit them and deserialize with `ignoreUnknownKeys = true`, structurally dropping them before reaching domain state or UI.
2. **Draft Isolation:** Assessments with `publication_status = "DRAFT"` **MUST NEVER** be returned to students, displayed in **امتحاناتي**, or trigger push notifications.
3. **Server-Bound Identity:** Android clients **MUST NOT** send `student_id` to any exam RPC. The backend derives identity strictly from `auth.uid()` -> active student link.
4. **Private Storage Only:** All question media and student essay answer photos reside in the private bucket `madar-assessment-submissions`. No public URLs are allowed.
5. **No Secrets in Clients:** Never embed a Supabase Service Role Key or third-party AI secret in Android or Electron Renderer code.
6. **Score Gating:**
   - Auto-graded MCQ provisional score (`provisional_score` / `mcq_auto_score`) is **NEVER** presented as the final exam grade.
   - `final_score` is displayed **ONLY** when attempt status is `APPROVED` (teacher explicitly approved).

---

## 2. Core Data Entities

### 2.1 Assessment (`OnlineAssessmentV2`)

| Field | Type | Required | Notes |
|---|---|---|---|
| `target_id` | UUID string | Yes (V1/V2 student assignment) | Target row ID tying assessment to the student |
| `assessment_id` | UUID string | Yes | Canonical exam ID |
| `title` | string | Yes | Exam title |
| `subject` | string | Yes | Subject name |
| `grade_id` | string \| null | No | Grade identifier |
| `teacher_id` | UUID string | Yes | Authoring teacher ID |
| `teacher_name` | string | Yes | Display name |
| `instructions` | string | No | Exam instructions shown before & during session |
| `starts_at` | ISO-8601 UTC string | Yes | Window opening timestamp |
| `ends_at` | ISO-8601 UTC string \| null | No | Window closing timestamp |
| `time_limit_minutes` | int \| null | No | Per-attempt duration cap in minutes |
| `max_score` | double | Yes | Total exam score |
| `max_attempts` | int | Yes | **Capped at 2 maximum** (`1..2`) |
| `publication_status` | enum | Yes | `DRAFT` (never sent to students), `PUBLISHED`, `CLOSED`, `ARCHIVED` |
| `retakes_allowed` | boolean | No | Enables attempt 2 when `max_attempts == 2` and attempt 1 is closed/approved/voided |
| `retake_starts_at` | ISO-8601 UTC \| null | No | Optional retake window start |
| `retake_ends_at` | ISO-8601 UTC \| null | No | Optional retake window end |
| `attempts_count` | int | Yes | Attempts started/consumed so far |
| `attempt_sequence` | int | Yes | Server sequence for deterministic attempt idempotency |
| `last_attempt_id` | UUID string \| null | No | Latest attempt ID |
| `last_attempt_status` | enum \| null | No | See section 3 |
| `last_submitted_at` | ISO-8601 UTC \| null | No | Last confirmed submission time |
| `provisional_score` | double \| null | No | MCQ auto-grade provisional score (labeled separately) |
| `final_score` | double \| null | No | **Only populated & shown when `APPROVED`** |
| `server_now` | ISO-8601 UTC \| null | No | Authoritative server timestamp for clock-offset calculation |
| `questions` | `QuestionV2[]` | Yes | Ordered by `question_number` ascending |

### 2.2 Question (`OnlineQuestionV2`)

| Field | Type | Required | Notes |
|---|---|---|---|
| `question_id` | UUID string | Yes | Stable ID used as key for answers, photos, and flags |
| `question_number` | int | Yes | 1-based display index |
| `question_type` | enum | Yes | `MCQ` \| `ESSAY` \| `SHORT_ANSWER` |
| `prompt` | string | Yes | Question text (RTL Arabic supported) |
| `max_score` | double | Yes | Question point value |
| `is_required` | boolean | Yes | Defaults to `true` |
| `options` | `OptionV2[]` | For `MCQ` | Empty for non-MCQ |
| `media` | `MediaV2[]` | No | Optional images attached to the question |

> **Teacher/Server-only fields (forbidden in student payloads):** `rubric`, `answer_key`.

### 2.3 MCQ Option (`OnlineQuestionOptionV2`)

| Field | Type | Required | Notes |
|---|---|---|---|
| `option_id` | UUID/string | Yes | Stable option ID saved when student selects an option |
| `option_text` | string | Yes | Display text |

> **Teacher/Server-only field (forbidden in student payloads):** `is_correct`.

### 2.4 Question Media (`OnlineQuestionMediaV2`)

| Field | Type | Required | Notes |
|---|---|---|---|
| `media_id` | string | Yes | Unique media identifier |
| `url` | string \| null | No | Short-lived signed URL (never public URL) |
| `storage_path` | string \| null | No | Private storage path |
| `mime_type` | string | No | e.g., `image/jpeg`, `image/png`, `image/webp` |
| `caption` | string \| null | No | Optional Arabic caption |

---

## 3. Attempt & Display Statuses

Backend attempt statuses:
- `NOT_STARTED`
- `IN_PROGRESS`
- `DRAFT_SAVED`
- `SUBMITTED`
- `PENDING_REVIEW`
- `PROVISIONAL_RESULT`
- `APPROVED`
- `EXPIRED` / `TIMED_OUT`
- `VOID` / `VOIDED`

Family UI (`امتحاناتي`) maps these strictly to the **10 canonical Arabic statuses**:
1. `لم يبدأ` — Scheduled in the future (`now < starts_at`)
2. `متاح الآن` — Published window open, attempts remaining
3. `بدأ بالفعل` — Active attempt exists on server with no saved answers yet
4. `مسودة إجابة محفوظة` — Active attempt has locally/remotely saved draft answers
5. `تم التسليم` — Submission confirmed by server
6. `بانتظار التصحيح` — Essay/manual review pending teacher grading
7. `نتيجة مبدئية` — Provisional MCQ score available; NOT final approved score
8. `نتيجة معتمدة` — Teacher explicitly approved final grade
9. `انتهى الوقت` — Window or attempt timer elapsed
10. `انتهت المحاولات` — `attempts_count >= max_attempts` (max 2)

---

## 4. Storage Layout (Private Bucket)

Bucket: `madar-assessment-submissions` (private, authenticated upload, RLS-scoped to student + owning teacher).

Essay answer photo path convention:
```text
<auth_user_id>/<target_id>/<attempt_id>/q_<question_id>/page_<page_order>_<sha256>.jpg
```

- Images captured via **in-app CameraX** are compressed (max dimension `1600px`, JPEG quality `82%`, EXIF-oriented) preserving handwriting readability.
- Local copies live strictly inside app-private storage:
  ```text
  filesDir/exam_answers/<student_id>/<attempt_id>/<question_id>/
  ```
- **Retention rule:** Local essay images are **NEVER deleted** until the server confirms both upload and RPC submission receipt.

---

## 5. Timing & Attempt Policy

1. **Server-Authoritative Timer:**
   - When `start_student_online_assessment_v2` returns `started_at`, `expires_at`, and optional `server_now`, the client computes `remainingAtFetchMs = max(0, expires_at - server_now)` and anchors it to `SystemClock.elapsedRealtime()`.
   - Countdown ticks monotonically using `elapsedRealtime()` delta — modifying device wall-clock **cannot** extend exam time.
2. **Idempotency:**
   - Every start and submit request sends a deterministic `idempotency_key` persisted per `(student_id, target_id, attempt_sequence)`.
   - Retrying after network failure or process restart reuses the same `attempt_id` and never creates duplicate attempts or duplicate submissions.
3. **Timeout Auto-Submit:**
   - When server-anchored remaining time hits `0`, editing is immediately frozen.
   - The app triggers automatic submission **ONCE** using the exact same `attempt_id`.
   - If offline or the server has not yet confirmed receipt, local answers and essay images remain preserved and the UI displays `"انتهى الوقت • بانتظار تأكيد الخادم"`.
4. **Max 2 Attempts Rule:**
   - `max_attempts` is clamped client-side to `1..2`.
   - Attempt 2 is blocked until Attempt 1 is `APPROVED` or `VOID`/`CLOSED` (never while `IN_PROGRESS`, `SUBMITTED`, or `PENDING_REVIEW`).

---

## 6. Unified V2 RPC Contract

| # | RPC Name | Caller | Purpose |
|---|---|---|---|
| 1 | `create_online_assessment_v2` | Desktop (Teacher) | Create a new online exam draft, questions and targets atomically. |
| 2 | `get_teacher_online_assessment_draft_v2` | Desktop (Teacher) | Read an owned draft, including private correct options and rubric. |
| 3 | `update_online_assessment_draft_v2` | Desktop (Teacher) | Update a draft before any attempt starts. |
| 4 | `register_online_assessment_question_media_v2` | Desktop (Teacher) | Register question images stored in the private question-media bucket. |
| 5 | `publish_online_assessment_v2` | Desktop (Teacher) | Validate the exam and publish it; enqueue student notifications. |
| 6 | `get_student_online_assessments_v2` | Family (Student) | Return published exams only; no answer key, rubric or correctness flags. |
| 7 | `start_student_online_assessment_v2` | Family (Student) | Idempotently start/resume an attempt with server time, expiry and a sanitized question snapshot. |
| 8 | `save_student_online_assessment_answers_v2` | Family (Student) | Autosave MCQ/short text and review flags, scoped to the active attempt. |
| 9 | `submit_student_online_assessment_v2` | Family (Student) | Submit answers and per-question essay pages; calculate MCQ scores server-side. |
| 10 | `get_student_online_assessment_attempt_results_v2` | Family (Student) | Return provisional MCQ score separately; final score only after teacher approval. |
| 11 | `get_teacher_online_assessment_attempt_v2` | Desktop (Teacher) | Read question answers, private key/rubric, page OCR and teacher-review data. |
| 12 | `record_teacher_online_assessment_ai_suggestions_v2` | Desktop (Teacher) | Persist local AI essay suggestions/evidence as non-final and not auto-approved. |
| 13 | `approve_student_online_assessment_v2` | Desktop (Teacher) | Record per-question human grades and select the final approved result. |

### Key Student Payloads

**`start_student_online_assessment_v2` params:**
```json
{
  "p_target_id": "<uuid>",
  "p_assessment_id": "<uuid>",
  "p_idempotency_key": "<uuid>"
}
```

**`save_student_online_assessment_answers_v2` params:**
```json
{
  "p_attempt_id": "<uuid>",
  "p_current_question_index": 2,
  "p_answers": [
    {
      "question_id": "<uuid>",
      "selected_option_id": "<option_id>",
      "short_answer_text": "",
      "flagged_for_review": false
    }
  ]
}
```

**`submit_student_online_assessment_v2` params:**
```json
{
  "p_target_id": "<uuid>",
  "p_attempt_id": "<uuid>",
  "p_idempotency_key": "<uuid>",
  "p_submit_reason": "MANUAL",
  "p_answers": [
    {
      "question_id": "<uuid>",
      "selected_option_id": "<option_id>",
      "short_answer_text": "...",
      "flagged_for_review": false
    }
  ],
  "p_essay_pages": [
    {
      "question_id": "<uuid>",
      "page_order": 1,
      "storage_path": "<user_id>/<target_id>/<attempt_id>/q_<question_id>/page_1_<sha256>.jpg",
      "original_file_name": "q1_page_1.jpg",
      "mime_type": "image/jpeg",
      "byte_size": 245120,
      "sha256": "<hex>"
    }
  ]
}
```

---

## 7. AI Suggestions and Final Approval Gate

- Local AI/OCR grading suggestions are stored per essay question as `ai_suggested_score` plus a private `ai_suggestion_payload` containing rationale, evidence, uncertainties and a teacher-attention flag.
- The V2 AI-suggestion RPC accepts only essay questions whose **every uploaded page** is OCR-ready, human-verified and no longer marked for teacher text verification.
- AI suggestions never change `assessment_attempt_sessions_v2.final_score`, never create an `assessment_final_results` row, and never change the attempt to `APPROVED`.
- The teacher must enter/confirm a score for every essay and short-answer question. The approved total must equal the sum of all question scores, including server-scored MCQs.
- Parent/student result feeds continue to read the existing `assessment_final_results` table, which is updated only after a successful teacher approval.

## 8. V1 Compatibility & Discrepancy Log

Existing live V1 RPCs documented in `docs/ONLINE_ESSAY_ASSESSMENTS.md`:
- `get_student_online_assessments` (no `server_now`, no `publication_status`, question `options` returned as `List<String>` instead of `{option_id, option_text}`, no `media`, no `provisional_score`).
- `start_student_online_assessment` (accepts `p_target_id` and `p_idempotency_key`; no `server_now` or `questions` snapshot).
- `submit_student_online_assessment` (document-level `p_documents` array only, no per-question `p_answers` or `p_essay_pages`).

**Client Transition Behavior:**
- Family Android attempts V2 RPCs first.
- ONLY when the backend explicitly reports the V2 RPC is missing/not deployed (`PGRST202` / `function ... does not exist`), `get_student_online_assessments_v2` and `start_student_online_assessment_v2` fall back gracefully to the existing live V1 RPCs and deterministically assign stable synthetic `option_id` values (`v1_opt_<questionId>_<index>`) so the single-question UI works cleanly without faking data.
- `save_student_online_assessment_answers_v2` never fails silently into fake success — when offline or V2 RPC is unavailable, drafts remain durably persisted in local private storage and are clearly surfaced to the student as locally saved pending server sync.
