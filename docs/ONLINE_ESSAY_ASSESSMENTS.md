# MADAR Family — Online Essay Assessments

## What this branch adds

- The existing Student Exams screen now includes an additional "امتحانات أونلاين" section; the existing exam results remain below it.
- Online assessments are loaded using the student-scoped `get_student_online_assessments` RPC.
- The student identity is not accepted from the UI as a free-form student ID. The backend binds the call to the signed-in active Family student.
- A student may choose one PDF or up to 20 ordered PDF/image files in one submission, with per-file and aggregate size checks.
- Submissions use the private `madar-assessment-submissions` bucket and the server-side `submit_student_online_assessment` RPC.
- The same attempt UUID is retained in the ViewModel after retryable failures so an ambiguous network result does not deliberately create a second attempt.
- A result is not displayed as final until the teacher approves it.

## Required shared backend contract

This Family branch depends on the additive migration from the Desktop branch:

`supabase/migrations/20261225183000_madar_online_essay_exam_pipeline.sql`

Apply it to a staging copy of the shared MADAR Supabase project first. Do not apply it to Production until RLS, Storage, RPC, and teacher/Family end-to-end checks pass.

## Offline behavior

Existing offline exam results continue to render from the current Family snapshot. Starting or submitting a timed online exam requires an internet connection; the UI does not claim that a submission was recorded while offline.

## Important limitations in this branch

- This is a student upload and receipt flow, not automatic handwriting transcription.
- No OCR text is fabricated or shown until a handwriting worker is connected and validated.
- It does not automatically grade or set a final score.
- The teacher remains responsible for opening the private files and approving the grade in Desktop.
- PDF page count is recorded by the future processing worker; this upload contract preserves each submitted document and its order.
