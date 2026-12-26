# MADAR Family — Online Essay Assessments

## What this branch adds

- The existing Student Exams screen now includes an additional "امتحانات أونلاين" section; the existing exam results remain below it.
- Online assessments are loaded using the student-scoped `get_student_online_assessments` RPC.
- The student identity is not accepted from the UI as a free-form student ID. The backend binds the call to the signed-in active Family student.
- A student may choose one PDF or up to 20 ordered PDF/image files in one submission, with per-file and aggregate size checks.
- Submissions use the private `madar-assessment-submissions` bucket and the server-side `submit_student_online_assessment` RPC.
- The attempt UUID is deterministic for target + ordered file contents + server-reported attempt sequence. A retry after a timeout keeps the same ID while no attempt was committed; a deliberate retake after an approved/voided attempt gets a new ID, even when the same files are selected.
- A result is not displayed as final until the teacher approves it.
- Retakes are enabled only when the teacher configured them, within the retake start/end window, and only after the previous attempt was approved or voided. Pending review cannot be bypassed by creating another attempt.
- The branch adds `start_student_online_assessment`; an authenticated verified student obtains a server-generated attempt ID and a frozen question snapshot before file selection. The active start record is private and the public student payload omits answer key and rubric.

## Required shared backend contract

This Family branch depends on the additive migration from the Desktop branch:

`supabase/migrations/20261225183000_madar_online_essay_exam_pipeline.sql` (already present in TeacherHub Production) and the additive branch-only update:

`supabase/migrations/20261226153000_madar_online_essay_parent_results_and_atomic_creation.sql`

The second migration is not applied to Production or Staging. The connected Staging project exists but is empty and has no TeacherHub baseline, so applying either migration there by itself is invalid. Build an approved baseline using historical schema migrations or use an isolated Local Supabase environment before running the new SQL.

## Offline behavior

Existing offline exam results continue to render from the current Family snapshot. Starting an online attempt normally calls the server to freeze its question snapshot. When connectivity is unavailable, Family still lets the student choose files into the encrypted offline outbox using its deterministic attempt key; the server snapshot is then captured only when that queued submission synchronizes. The UI does not claim that a submission was accepted by the server while offline.

## Important limitations in this branch

- This is a student upload and receipt flow, not automatic handwriting transcription.
- No OCR text is fabricated or shown until a handwriting worker is connected and validated.
- It does not automatically grade or set a final score.
- The teacher remains responsible for opening the private files and approving the grade in Desktop.
- PDF page count is recorded by the future processing worker; this upload contract preserves each submitted document and its order.


## Parent result rollout

The parent exams/grades repository now requests the additive
`get_parent_online_assessment_results(p_family_student_id, p_limit, p_offset)`
RPC alongside the existing `get_parent_exams` RPC. The existing traditional exam
feed remains unchanged. Online essay rows are deduplicated by result/attempt ID
and mapped into the existing parent exam card, so no parallel result UI is created.

The server RPC requires an active parent session and an active, verified
parent-to-student relationship. It returns rows only when the linked attempt is
`APPROVED` and has `approved_at`; it does not return rubric, answer key, OCR
candidates, or unapproved AI suggestions. The RPC is introduced by the additive
Desktop migration
`20261226153000_madar_online_essay_parent_results_and_atomic_creation.sql`.
Until that migration is deployed to a test backend, Family tolerates only the
specific missing-RPC/schema-cache response and continues displaying traditional
results; other backend errors remain visible.
