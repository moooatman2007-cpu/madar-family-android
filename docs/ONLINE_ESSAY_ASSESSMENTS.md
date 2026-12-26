# MADAR Family — Online Assessments

## Student assessment flow

- The current student navigation uses the online assessment V2 screens and the server-issued attempt snapshot.
- Attempt start is idempotent and bound to the authenticated Family student. The app does not choose or submit an arbitrary student identity.
- Answers and essay pages are associated with the active attempt and question. The server remains authoritative for timing, MCQ scoring, submission state, and the final approved score.
- A provisional MCQ score is not presented as a final grade. The final result becomes available only after teacher approval.

## Parent result flow

- Parent exam history combines the existing `get_parent_exams` feed with `get_parent_online_assessment_results(p_family_student_id, p_limit, p_offset)`.
- The client paginates the feeds, merges by `source_id`, and sorts the combined rows by exam date.
- The online result RPC requires an active parent session and a verified active relationship to the requested child. It returns only attempts selected in `assessment_final_results` whose attempt is `APPROVED` and has `approved_at`.
- Answer keys, rubrics, OCR candidates, and unapproved AI suggestions are not part of the parent result payload.

## Production backend

- The parent online-result RPC is present in TeacherHub Production under migration `20261226124258_madar_online_essay_parent_results_and_atomic_creation`.
- The migration history and deployed function definition were checked against Production on 2026-12-26.
- Existing traditional exam results remain available alongside the online essay results.

## Verification boundary

Automated Android CI and APK assembly verify compilation and configured tests. They do not replace a real two-account test using separate student and parent sessions, nor a complete teacher-to-student-to-parent exam run.
