# MADAR FAMILY — BACKEND API & CONTRACT REFERENCE

## 1. Unified Error Codes

| الرمز (`error_code` / `SQLERRM`) | المعنى | التصرف المتوقع في Android |
|---|---|---|
| `UNAUTHENTICATED` | لا توجد جلسة صالحة (`auth.uid() IS NULL`) | إعادة التوجيه لشاشة تسجيل الدخول |
| `INVALID_ROLE` | الحساب لا يملك صلاحية الدور المطلوب | رفض السياق وإعادة فحص `get_my_madar_account_context()` |
| `NOT_LINKED` | الطالب أو المدرس غير مرتبط بالحساب | عرض حالة فارغة / شاشة الربط |
| `INVITATION_EXPIRED` / `EXPIRED` | كود الدعوة منتهي الصلاحية | طلب كود جديد من المدرس / ولي الأمر |
| `INVITATION_USED` / `INVITATION_REDEEMED` | كود الدعوة مستخدم مسبقاً | عرض رسالة خطأ واضحة |
| `ALREADY_LINKED` | سجل الطالب عند المدرس مربوط بالفعل بهوية أخرى | توجيه للتواصل مع المدرس/الدعم |
| `PENDING_VERIFICATION` | البريد أو العلاقة بانتظار التحقق | إبقاء شاشة الانتظار |
| `NO_PERMISSION` | صلاحية العلاقة لا تسمح بهذه العملية | عرض `ScreenUiState.NoPermission` |
| `NOT_FOUND` | السجل غير موجود | عرض `ScreenUiState.Empty` أو خطأ مناسب |
| `RATE_LIMITED` | تجاوز 5 محاولات فاشلة خلال 15 دقيقة | منع المحاولة مؤقتاً 15 دقيقة |
| `TEMPORARY_FAILURE` | خطأ خادم مؤقت | إعادة المحاولة لاحقاً |

---

## 2. Android `MadarContracts.kt` -> Backend RPC / Edge Function Mapping

| Kotlin Contract Method | Backend RPC / Edge Function | Database Sources | Returned DTO / Shape |
|---|---|---|---|
| `AuthContract.registerParent` | Edge: `madar-family-auth-signup` (`PARENT`) | `auth.users`, `parent_profiles` | `{ user_id, account_type, requires_email_verification }` |
| `AuthContract.signIn` | Supabase Auth + `get_parent_account_context` + `get_parent_profile` | `auth.users`, `parent_profiles`, `parent_student_links` | `ParentAccount` + `VerifiedAccountSession` |
| `AuthContract.signInStudent` | Supabase Auth + `get_student_account_context` | `auth.users`, `family_students` | `VerifiedAccountSession(boundStudentId)` |
| Student Signup (Invite) | Edge: `madar-family-auth-signup` (`STUDENT`) + `redeem_student_account_invitation` | `student_account_invitations`, `family_students` | `{ user_id, bound_student_id }` |
| `ParentDataRepository.getParentAccount` | `get_parent_profile()` | `parent_profiles` | `ParentAccount` |
| `ParentDataRepository.getChildren` | `get_parent_children()` | `parent_student_links`, `family_students`, `student_teacher_links`, `homework`, `attendance` | `List<ChildStudent>` |
| `ParentDataRepository.getTeachersForStudent` | `get_parent_child_teachers(p_family_student_id)` | `student_teacher_links`, `students`, `teachers`, `groups`, `grades` | `List<TeacherLink>` |
| `ParentDataRepository.getAllTeachers` | `get_parent_teachers(NULL)` | `student_teacher_links`, `teachers`, `groups` | `List<TeacherLink>` |
| `ParentDataRepository.getRecentActivities` | `get_parent_child_activity(p_family_student_id)` | `attendance`, `homework`, `exams`, `recitations` | `List<ActivityEvent>` |
| `ParentDataRepository.getAttendanceRecords` | `get_parent_attendance(...)` | `attendance`, `teachers`, `groups` | `List<AttendanceRecord>` |
| `ParentDataRepository.getHomeworkTasks` | `get_parent_homework(...)` | `homework`, `teachers`, `family_students` | `List<HomeworkTask>` |
| `ParentDataRepository.getExamResults` | `get_parent_exams(...)` | `exams`, `teachers` | `List<ExamResult>` |
| `ParentDataRepository.getSubjectProgressSeries` | `get_parent_academic_progress(p_family_student_id)` | `exams`, `teachers` | `List<SubjectProgressSeries>` |
| `ParentDataRepository.getAcademicReports` | `get_parent_monthly_reports(...)` / `get_parent_child_reports(...)` | `monthly_reports`, `teachers` | `List<AcademicReport>` |
| `ParentDataRepository.getPaymentRecords` | `get_parent_payments(...)` | `lesson_payments`, `teachers` | `List<PaymentRecord>` |
| `ParentDataRepository.getWeeklySchedule` | `get_parent_schedule(...)` | `groups`, `group_days`, `teachers` | `List<ScheduleSession>` |
| `ParentDataRepository.getAnnouncements` | `get_parent_announcements(...)` | `teacher_announcements`, `teacher_announcement_targets` | `List<AnnouncementItem>` |
| `ParentDataRepository.getNotifications` | `get_parent_notifications(...)` | `family_notifications` | `List<NotificationItem>` |
| `ParentDataRepository.getMessageThreads` | `get_parent_message_threads(...)` | `family_message_threads`, `family_messages` | `List<MessageThread>` |
| `ParentDataRepository.evaluateLinkCode` | `redeem_student_link_code(...)` | `link_invitations`, `family_students`, `student_teacher_links` | `{ success, error_code, family_student_id }` |
| `StudentDataRepository.getStudentProfile` | `get_student_profile()` | `family_students`, `student_teacher_links`, `students` | `StudentProfileSummary` |
| `StudentDataRepository.getLinkedTeachers` | `get_student_teachers()` | `student_teacher_links`, `teachers`, `groups` | `List<TeacherLink>` |
| `StudentDataRepository.getAttendanceRecords` | `get_student_attendance(...)` | `attendance`, `teachers` | `List<AttendanceRecord>` |
| `StudentDataRepository.getHomeworkTasks` | `get_student_homework(...)` | `homework`, `teachers` | `List<HomeworkTask>` |
| `StudentDataRepository.getExamResults` | `get_student_exams(...)` | `exams`, `teachers` | `List<ExamResult>` |
| `StudentDataRepository.getSubjectProgressSeries` | `get_student_academic_progress()` | `exams`, `teachers` | `List<SubjectProgressSeries>` |
| `StudentDataRepository.getWeeklySchedule` | `get_student_schedule()` | `groups`, `group_days`, `teachers` | `List<ScheduleSession>` |
| `StudentDataRepository.getAnnouncements` | `get_student_announcements(...)` | `teacher_announcements`, `teacher_announcement_targets` | `List<AnnouncementItem>` |
| `StudentDataRepository.getNotifications` | `get_student_notifications(...)` | `family_notifications` (excl. payments) | `List<NotificationItem>` |
| `StudentDataRepository.getMessageThreads` | `get_student_message_threads()` | `family_message_threads` (`allow_student_participation=true`) | `List<MessageThread>` |

---

## 3. Complete RPC & Edge Function Signatures

### Identity, Invitations & Context (Phase 1)
- `get_my_madar_account_context()` -> `(authenticated_user_id uuid, available_roles text[], active_role text, bound_student_id uuid, children_count integer, account_status text)`
- `set_my_active_madar_role(p_role text)` -> `text`
- `register_parent_profile(p_full_name text, p_phone text, p_email text)` -> `uuid`
- `create_student_link_invitation(p_teacher_student_id uuid, p_ttl_hours integer DEFAULT 72)` -> `(invitation_id uuid, invite_code text, expires_at timestamptz)`
- `redeem_student_link_code(p_code text, p_target_family_student_id uuid DEFAULT NULL, p_student_display_name text DEFAULT NULL, p_relationship text DEFAULT 'guardian')` -> `(success boolean, error_code text, error_message text, family_student_id uuid, student_teacher_link_id uuid, link_status text)`
- `create_student_account_invitation(p_family_student_id uuid, p_ttl_hours integer DEFAULT 48)` -> `(invitation_id uuid, invite_code text, expires_at timestamptz)`
- `redeem_student_account_invitation(p_code text)` -> `(success boolean, error_code text, error_message text, family_student_id uuid)`
- `link_co_parent_to_student(p_family_student_id uuid, p_co_parent_id uuid, p_relationship text, p_can_manage_links boolean, p_can_view_payments boolean)` -> `uuid`
- `update_parent_student_link_status(p_link_id uuid, p_new_status text)` -> `uuid`
- `revoke_link_invitation(p_invitation_id uuid)` -> `uuid`

### Parent APIs (Phase 2)
- `get_parent_account_context()`, `get_parent_profile()`, `update_parent_profile(p_full_name, p_phone, p_email)`
- `get_notification_preferences()`, `update_notification_preferences(...)`, `register_fcm_token(p_device_token, p_platform)`
- `get_parent_children()`, `get_parent_child_profile(p_family_student_id)`, `get_parent_child_teachers(p_family_student_id)`, `get_parent_child_summary(p_family_student_id)`, `get_parent_child_activity(p_family_student_id, p_limit, p_offset)`, `get_parent_pending_links()`, `get_parent_link_status(p_link_id)`, `get_parent_dashboard_summary()`
- `get_parent_attendance(...)`, `get_parent_attendance_summary(...)`, `get_parent_homework(...)`, `get_parent_homework_details(p_homework_id)`, `get_parent_homework_summary(p_family_student_id)`
- `get_parent_exams(...)`, `get_parent_exam_details(p_exam_id)`, `get_parent_recitations(...)`, `get_parent_monthly_reports(...)`, `get_parent_academic_progress(p_family_student_id)`
- `get_parent_payments(...)`, `get_parent_payment_summary(p_family_student_id)`
- `get_parent_teachers(...)`, `get_parent_teacher_details(...)`, `get_parent_child_group_details(...)`, `get_parent_schedule(...)`, `get_parent_teacher_schedule(...)`, `get_parent_daily_schedule(...)`, `get_parent_child_reports(...)`, `get_parent_family_summary_report(...)`

### Student APIs (Phase 2)
- `get_student_account_context()`, `get_student_profile()`, `get_student_dashboard_summary()`, `get_student_teachers()`, `get_student_teacher_details(p_teacher_id)`
- `get_student_attendance(...)`, `get_student_homework(...)`, `get_student_homework_details(p_homework_id)`, `get_student_exams(...)`, `get_student_exam_details(p_exam_id)`, `get_student_recitations(...)`
- `get_student_schedule()`, `get_student_announcements(p_limit, p_offset)`, `get_student_notifications(p_limit, p_offset)`, `get_student_academic_progress()`, `get_student_learning_materials()`

### Announcements, Messaging & Notifications (Phase 2)
- `create_teacher_announcement(...)`, `update_teacher_announcement(...)`, `publish_teacher_announcement(p_announcement_id)`, `archive_teacher_announcement(p_announcement_id)`, `get_teacher_announcement_recipients(p_announcement_id)`, `get_parent_announcements(...)`
- `create_family_message_thread(...)`, `get_parent_message_threads(...)`, `get_student_message_threads()`, `get_teacher_message_threads(...)`, `get_family_thread_messages(...)`, `send_family_message(...)`, `send_teacher_reply(...)`, `mark_family_message_read(p_message_id)`
- `get_parent_notifications(...)`, `mark_family_notification_read(p_notification_id)`
- `claim_family_notification_outbox_batch(p_batch_size, p_lease_seconds)` (`service_role` only)
- `complete_family_notification_outbox_item(p_outbox_id, p_lease_token, p_status, p_error)` (`service_role` only)

### Edge Functions
1. `POST /functions/v1/madar-family-auth-signup` — Body: `{ accountType: "PARENT" | "STUDENT", email, password, fullName?, phone?, studentInviteCode? }`.
2. Existing-account OTP actions use the same endpoint: `{ action: "REQUEST_LOGIN_OTP", email }` for passwordless login and `{ action: "RESEND_OTP", email }` to resend a parent verification code. Both actions use `shouldCreateUser: false`; they never create another account.
3. After `verifyEmailOtp` creates an authenticated session, the app sets or repairs the password via authenticated `auth.modifyUser { password = newPassword }`. This is required for an OTP-only account that has no password credential.
4. `POST /functions/v1/dispatch-family-notifications` — Invoked by cron/worker (`service_role`), claims outbox items and dispatches FCM HTTP v1 notifications.
