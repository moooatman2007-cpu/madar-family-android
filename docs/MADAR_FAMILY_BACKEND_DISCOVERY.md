# MADAR FAMILY — PHASE 1: COMPLETE BACKEND DISCOVERY & READ-ONLY AUDIT

> **نطاق الفحص:** فحص قراءة فقط (Read-Only) لقاعدة بيانات Supabase (`TeacherHub` — `oknpfsvmopdsgsfbbdcs`)، سياسات RLS، دوال RPC، Edge Functions، نظام المصادقة (`auth.users`)، والكود المصدري لتطبيق **MADAR FAMILY** (Android / Kotlin / Jetpack Compose).
> **تاريخ الفحص:** 2026-12-10
> **الوضع:** لم يتم إجراء أي تعديل على قاعدة البيانات أو التطبيقات.

---

## 1. خريطة قاعدة البيانات الحالية (Database Schema Map)

قاعدة البيانات تعمل على PostgreSQL 17 (`db.oknpfsvmopdsgsfbbdcs.supabase.co`) وتحتوي على الجداول التالية ذات الصلة بمنظومة مدار (جميعها مفعّل عليها `RLS = true`):

| اسم الجدول الفعلي | الصفوف | Primary Key | أهم الأعمدة والعلاقات (Foreign Keys) | مصدر البيانات / التطبيق |
|---|---:|---|---|---|
| `public.teachers` | 4 | `id (uuid)` | `email`, `full_name`, `phone_number`, `subject`, `center_name`, `account_status`, `subscription_status`, `plan_id` | تطبيق المدرس (Auth `auth.users`) |
| `public.organizations` | 3 | `id (uuid)` | `owner_teacher_id -> teachers.id`, `name`, `slug`, `status`, `is_qa` | تطبيق المدرس |
| `public.organization_members` | 3 | `id (uuid)` | `organization_id -> organizations.id`, `teacher_id -> teachers.id`, `role`, `status`, `permissions (jsonb)` | تطبيق المدرس |
| `public.students` | 24 | `id (uuid)` | `teacher_id -> teachers.id`, `organization_id -> organizations.id`, `grade_id -> grades.id`, `group_id -> groups.id`, `student_code`, `full_name`, `parent_phone`, `alternative_phone`, `has_whatsapp`, `deleted_at` | تطبيق المدرس (بيانات فعلية/اختبارية) |
| `public.grades` | 15 | `id (uuid)` | `teacher_id -> teachers.id`, `organization_id -> organizations.id`, `name`, `display_order` | تطبيق المدرس |
| `public.groups` | 12 | `id (uuid)` | `teacher_id -> teachers.id`, `grade_id -> grades.id`, `organization_id -> organizations.id`, `name`, `active`, `start_time`, `end_time`, `capacity`, `location` | تطبيق المدرس |
| `public.group_days` | 23 | مركب | `teacher_id`, `group_id -> groups.id`, `day_of_week`, `organization_id -> organizations.id` | تطبيق المدرس |
| `public.student_enrollments` | 2 | `id (uuid)` | `student_id -> students.id`, `teacher_id -> teachers.id`, `organization_id -> organizations.id`, `grade_id -> grades.id`, `group_id -> groups.id`, `starts_at`, `ends_at`, `validity (tstzrange)` | تطبيق المدرس |
| `public.attendance` | 12 | `id (uuid)` | `teacher_id -> teachers.id`, `student_id -> students.id`, `group_id -> groups.id`, `organization_id -> organizations.id`, `date`, `status`, `note` | تطبيق المدرس |
| `public.homework` | 1 | `id (uuid)` | `teacher_id -> teachers.id`, `student_id -> students.id`, `organization_id -> organizations.id`, `title`, `description`, `homework_date`, `due_date`, `status` | تطبيق المدرس |
| `public.recitations` | 4 | `id (uuid)` | `teacher_id -> teachers.id`, `student_id -> students.id`, `organization_id -> organizations.id`, `date`, `title`, `content`, `score`, `max_score`, `note` | تطبيق المدرس |
| `public.exams` | 2 | `id (uuid)` | `teacher_id -> teachers.id`, `student_id -> students.id`, `organization_id -> organizations.id`, `date`, `exam_name`, `subject`, `score`, `max_score`, `note` | تطبيق المدرس |
| `public.monthly_reports` | 5 | `id (uuid)` | `teacher_id -> teachers.id`, `student_id -> students.id`, `organization_id -> organizations.id`, `month`, `year`, `teacher_note` | تطبيق المدرس |
| `public.lesson_payments` | 3 | `id (uuid)` | `teacher_id -> teachers.id`, `student_id -> students.id`, `organization_id -> organizations.id`, `year`, `month`, `amount`, `is_paid`, `paid_at` | تطبيق المدرس |
| `public.notifications` | 17 | `id (uuid)` | `teacher_id`, `student_id`, `attendance_id`, `notification_type`, `channel`, `status`, `source_id`, `source_type`, `waha_message_id` | نظام إشعارات WhatsApp (WAHA) |
| `public.push_notification_tokens` | 0 | `id (uuid)` | `user_id`, `device_token`, `platform`, `is_active`, `last_seen_at` | Push (FCM) جاهز ولم يُملأ بعد |
| `public.push_notifications` | 0 | `id (uuid)` | `recipient_user_id`, `event_type`, `title`, `body`, `data (jsonb)`, `dedupe_key`, `status`, `delivered_at` | Push (FCM) جاهز ولم يُملأ بعد |
| `public.teacher_broadcast_notifications` | 0 | `id (uuid)` | `sender_admin_id`, `target_scope`, `target_filter (jsonb)`, `title`, `body`, `status` | إشعارات الإدارة للمدرسين |
| `public.subscription_plans` | 4 | `id (uuid)` | `code`, `name`, `monthly_price`, `student_limit`, `features (jsonb)`, `is_active` | اشتراكات المدرسين |
| `public.subscriptions` | 2 | `id (uuid)` | `organization_id -> organizations.id`, `plan_id -> subscription_plans.id`, `status`, `current_period_start`, `current_period_end` | اشتراكات المدرسين |
| `public.subscription_payment_requests` | 0 | `id (uuid)` | `organization_id`, `teacher_id`, `plan_id`, `amount`, `payment_method`, `status`, `proof_url` | طلبات دفع اشتراك المدرسين |

> **ملاحظة:** توجد أيضاً جداول تقييمات وحضور متقدمة (`assessments`, `assessment_targets`, `assessment_attempts`, `assessment_final_results`, `attendance_sessions`, `homework_assignments`, `recitation_rubrics`, إلخ) وجميعها حالياً **0 صفوف** (غير مستخدمة فعلياً بعد).

---

## 2. خريطة تطبيق المدرس (مصدر الحقيقة لكل وظيفة)

بناءً على Schema قاعدة البيانات وEdge Functions:
- **إضافة الطالب:** تُنشأ في `public.students` مرتبطةً مباشرة بـ `teacher_id` و `organization_id` و `grade_id` و `group_id` مع توليد `student_code` تلقائياً عبر `student_code_counter` في `teachers`.
- **بيانات ولي الأمر:** تُخزن حالياً كنص فقط داخل `students.parent_phone` (إجباري `NOT NULL`) و `students.alternative_phone` و `students.has_whatsapp`. **لا يوجد جدول أولياء أمور ولا حسابات Auth لهم.**
- **الحضور:** يُسجل في `public.attendance` (لكل `student_id` + `teacher_id` + `date`).
- **الواجبات:** تُسجل في `public.homework` (لكل `student_id` + `teacher_id`).
- **التسميع والاختبارات:** تُسجل في `public.recitations` و `public.exams` و `public.monthly_reports`.
- **المدفوعات:** تُسجل في `public.lesson_payments` (شهرياً: `year`, `month`, `amount`, `is_paid`, `paid_at`).
- **الإعلانات/الإشعارات:** إشعارات الحضور والواجبات والاختبارات تُرسل حالياً عبر WhatsApp (WAHA) وتُسجل في `public.notifications` و `*_notification_events`.

---

## 3. خريطة تطبيق الأسرة (MADAR FAMILY)

التطبيق الأمامي مكتمل بـ **Kotlin + Jetpack Compose + MVVM + Repository Pattern** في:
- [MadarModels.kt](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/app/src/main/java/com/example/domain/model/MadarModels.kt)
- [MadarContracts.kt](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/app/src/main/java/com/example/domain/repository/MadarContracts.kt)
- [MadarRoutes.kt](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/app/src/main/java/com/example/presentation/navigation/MadarRoutes.kt)

### الشاشات والعقود:
- **مسار ولي الأمر (`ParentDataRepository`)**:
  - `HOME`, `CHILDREN`, `CHILD_PROFILE/{childId}`, `TEACHER_DETAILS/{studentId}/{teacherId}`, `ATTENDANCE/{studentId}`, `HOMEWORK`, `EXAMS/{studentId}`, `REPORTS/{studentId}`, `PAYMENTS`, `SCHEDULE`, `ANNOUNCEMENTS`, `NOTIFICATIONS`, `NOTIFICATION_SETTINGS`, `MESSAGING`, `MESSAGE_THREAD/{threadId}`, `LINK_CHILD`, `FAMILY_RELATIONS`, `ACCOUNT`.
- **مسار الطالب (`StudentDataRepository` — مقيد بـ `boundStudentId`)**:
  - `STUDENT_HOME`, `STUDENT_TEACHERS`, `STUDENT_TEACHER_DETAILS/{teacherId}`, `STUDENT_ATTENDANCE`, `STUDENT_HOMEWORK`, `STUDENT_EXAMS`, `STUDENT_SCHEDULE`, `STUDENT_ANNOUNCEMENTS`, `STUDENT_NOTIFICATIONS`, `STUDENT_NOTIFICATION_SETTINGS`, `STUDENT_JOIN_TEACHER`, `STUDENT_MESSAGING`, `STUDENT_MESSAGE_THREAD/{threadId}`, `STUDENT_ACCOUNT`.
  - **ملاحظة أمنية مهمة في الكود:** `StudentDataRepository` لا يكشف أبداً بيانات الإخوة أو المدفوعات (`payments`) أو العلاقات الأسرية.
- **حالات الواجهة (`ScreenUiState<T>`)**: `Loading`, `Success`, `Empty`, `Error`, `NoInternet`, `NoPermission`, `DataUnavailable`.
- **بيانات Preview:** موجودة في `PreviewData.kt` و `PreviewMadarRepository.kt`، بينما الإنتاج يستخدم حالياً `UnconfiguredProductionRepository` لحين ربط Supabase.

---

## 4. طريقة إنشاء الطلاب حالياً وهوية الطالب

- **لا يوجد `user_id` في `public.students`**.
- الطالب يمتلك `id (uuid)` مستقل **لكل سجل عند كل مدرس**.
- إذا درس نفس الطالب عند مدرسين مختلفين، **يُنشأ له سجلان منفصلان** في `public.students` (بـ `teacher_id` مختلف و `student_code` مختلف).
- **دليل عملي من قاعدة البيانات:** من أصل `24` طالباً لدى `3` مدرسين، هناك `3` أرقام هواتف أولياء أمور مميزة (`distinct_parent_phones = 3`)، و**رقمان منها (`2`) يتكرران عند أكثر من مدرس**.
- **الخلاصة:** لا يجوز دمج السجلات تلقائياً بناءً على الاسم أو رقم الهاتف وحده، بل يجب إنشاء **هوية طالب عائلية موحدة (`family_students`)** ترتبط بسجلات المدرسين (`students.id`) عبر جدول ربط موثّق (`student_teacher_links`) بكود دعوة/تحقق.

---

## 5. طريقة ربط الطالب بأكثر من مدرس

```text
Parent (auth.users + parent_profiles)
  │
  ▼ (parent_student_links)
Family Student (family_students — الهوية الموحدة للابن)
  │
  ▼ (student_teacher_links — ربط موثّق بكود الدعوة/التحقق)
Teacher Student Records (public.students — سجل مستقل لكل مدرس)
  │
  ├──▶ attendance (الحضور)
  ├──▶ homework (الواجبات)
  ├──▶ exams & recitations & monthly_reports (الاختبارات والتسميع والتقارير)
  ├──▶ lesson_payments (المدفوعات — لولي الأمر فقط)
  └──▶ groups & group_days (الجدول الأسبوعي)
```

---

## 6. نموذج حساب ولي الأمر (Parent Account)

- **التسجيل/الدخول:** عبر `auth.users` (البريد الإلكتروني أو الهاتف + كلمة المرور / OTP).
- **الدور (`role`):** يُخزن في `auth.users.raw_app_meta_data->>'role' = 'PARENT'` (يُعيّن من السيرفر/Trigger فقط، **ولا يُسمح للمستخدم بتعديله من Android**).
- **الملف الشخصي:** جدول `parent_profiles` (`id = auth.uid()`, `full_name`, `phone`, `email`).
- **تعدد الأبناء وتعدد أولياء الأمور:** جدول `parent_student_links` (`parent_id`, `family_student_id`, `relationship`, `is_primary`, `status`).

---

## 7. نموذج حساب الطالب (Student Account)

- **التسجيل/الدخول:** عبر `auth.users` بدور `raw_app_meta_data->>'role' = 'STUDENT'`، مع ربطه بـ `family_students.user_id` (أو `student_accounts`).
- **تقييد الجلسة:** عند تسجيل الدخول، يتحقق التطبيق (`VerifiedAccountSession`) من وجود `boundStudentId` غير فارغ.
- **الصلاحيات:** يرى الطالب سجلاته المرتبطة بـ `family_student_id` فقط (الحضور، الواجبات، الاختبارات، الجدول، الإعلانات)، **وممنوع تماماً** من رؤية `lesson_payments` أو بيانات الإخوة أو `family_relations`.

---

## 8. خريطة الصلاحيات (RLS & Security Audit)

- **الوضع الحالي:** جميع الجداول مفعّل عليها RLS، لكن **جميع السياسات الحالية مخصصة للمدرسين (`teacher_id` / `organization_id`) والأدمن فقط**.
- **لا يوجد أي وصول حالي** لولي الأمر أو الطالب لقراءة `students`, `attendance`, `homework`, `exams`, `recitations`, `monthly_reports`, `lesson_payments`, `groups`, `group_days`, `teachers`.
- **توصية أمنية:** عند إضافة سياسات RLS لـ `PARENT` و `STUDENT`:
  - استخدام دوال `SECURITY DEFINER` مع `SET search_path = public` (مثل `is_parent_of_student(student_id)` و `is_linked_student(student_id)`) لتجنب التعقيد ومنع تسرب البيانات.
  - منع الطالب من `SELECT` على `lesson_payments`.
  - منع ولي الأمر/الطالب من أي `INSERT/UPDATE/DELETE` على الجداول الأكاديمية والمالية الخاصة بالمدرس.

---

## 9. خريطة الربط بين شاشات التطبيق وقاعدة البيانات

| شاشة التطبيق | البيانات المطلوبة | جدول المصدر | طريقة الجلب | الصلاحيات |
|---|---|---|---|---|
| `HOME` / `CHILDREN` | قائمة الأبناء + ملخص الحالة | `family_students` + `parent_student_links` + `students` | PostgREST / RPC | `PARENT` (أبناؤه فقط) |
| `TEACHER_DETAILS` | بيانات المدرس + المجموعة | `teachers` + `groups` + `group_days` | PostgREST (عبر `student_teacher_links`) | `PARENT` / `STUDENT` |
| `ATTENDANCE` | سجل الحضور والغياب | `attendance` | PostgREST | `PARENT` / `STUDENT` |
| `HOMEWORK` | الواجبات وحالتها | `homework` | PostgREST | `PARENT` / `STUDENT` |
| `EXAMS` / `REPORTS` | الاختبارات، التسميع، التقارير | `exams`, `recitations`, `monthly_reports` | PostgREST | `PARENT` / `STUDENT` |
| `PAYMENTS` | المستحقات والمدفوعات | `lesson_payments` | PostgREST | **`PARENT` فقط** |
| `SCHEDULE` | الجدول الأسبوعي | `groups` + `group_days` | PostgREST | `PARENT` / `STUDENT` |
| `NOTIFICATIONS` | الإشعارات | `push_notifications` + `notifications` | PostgREST | `PARENT` / `STUDENT` |
| `LINK_CHILD` / `JOIN_TEACHER` | التحقق من كود الدعوة والربط | `link_invitations` | RPC (`SECURITY DEFINER`) | `PARENT` / `STUDENT` |

---

## 10. جميع RPC و Edge Functions المطلوبة مستقبلاً

- **RPC Functions (`SECURITY DEFINER` + `search_path = public`)**:
  1. `redeem_student_link_code(p_code text)` — للتحقق من كود الدعوة وربط `family_student` بسجل `students` عند المدرس.
  2. `get_parent_dashboard_summary()` — لتجميع ملخص الأبناء والحضور والواجبات في طلب واحد.
  3. `register_fcm_token(p_token text, p_platform text)` — لتحديث `push_notification_tokens`.
- **Edge Functions**:
  1. `dispatch-family-push` — إرسال إشعارات FCM لأولياء الأمور والطلاب عند تسجيل غياب/واجب/نتيجة/دفعة.
  2. `generate-student-invite` — (اختياري للمدرس) توليد كود دعوة/QR آمن ومؤقت للطالب.

---

## 11. المخاطر والتعارضات

1. **تعارض رقم الهاتف:** الاعتماد على `parent_phone` وحده للربط التلقائي خطر أمني (قد يتغير الرقم أو يُكتب بصيغ مختلفة أو يخص شخصاً آخر). الحل: الربط عبر **كود دعوة موثّق** أو تحقق OTP.
2. **تعدد سجلات الطالب:** نفس الطالب له `student_id` مختلف عند كل مدرس؛ يجب أن تتعامل شاشات التطبيق مع `family_student_id` كمعرّف رئيسي وتجمع البيانات من جميع `student_teacher_links`.
3. **الخصوصية المالية:** يجب عزل `lesson_payments` تماماً عن دور `STUDENT` على مستوى RLS وليس فقط في واجهة Android.

---

## 12. ما يمكن إعادة استخدامه vs ما يحتاج إلى تطوير جديد

- **يمكن إعادة استخدامه مباشرة:**
  - جميع جداول المدرس الحالية (`teachers`, `students`, `attendance`, `homework`, `recitations`, `exams`, `monthly_reports`, `lesson_payments`, `groups`, `group_days`).
  - جداول الإشعارات الجاهزة (`push_notification_tokens`, `push_notifications`).
  - واجهة Android بالكامل (`MadarModels.kt`, `MadarContracts.kt`, ViewModels, Screens).
- **يحتاج إلى تطوير جديد:**
  - جداول الهوية والربط: `parent_profiles`, `family_students`, `parent_student_links`, `student_teacher_links`, `link_invitations`, `notification_preferences`.
  - سياسات RLS جديدة لقراءة ولي الأمر والطالب.
  - دوال RPC للربط وتطبيق `SupabaseParentRepository` و `SupabaseStudentRepository` و `SupabaseAuthContract` في Android.

---

## 13. التصميم المقترح للـ Backend (المرحلة القادمة)

- الحفاظ على جداول المدرس الحالية كما هي دون نسخ أو نقل بيانات.
- إضافة طبقة الربط العائلية فوقها:
  - `parent_profiles` (`id uuid PK -> auth.users.id`)
  - `family_students` (`id uuid PK`, `user_id uuid nullable -> auth.users.id`, `full_name`, `grade_label`)
  - `parent_student_links` (`parent_id`, `family_student_id`, `relationship`, `status`)
  - `student_teacher_links` (`family_student_id`, `teacher_student_id -> students.id`, `teacher_id`, `verified_at`)
  - `link_invitations` (`code`, `teacher_student_id`, `expires_at`, `used_by`, `status`)
  - `notification_preferences` (`user_id`, `attendance_enabled`, `homework_enabled`, `exams_enabled`, `payments_enabled`)

---

## 14. خطة Migrations المستقبلية (عند الموافقة)

1. **Migration 1:** إنشاء جداول `parent_profiles`, `family_students`, `parent_student_links`, `student_teacher_links`, `link_invitations`, `notification_preferences`.
2. **Migration 2:** إضافة دوال المساعدة الأمنية (`is_parent_of_teacher_student`, `is_student_of_teacher_student`) و `redeem_student_link_code`.
3. **Migration 3:** إضافة سياسات RLS للقراءة (`SELECT`) لولي الأمر والطالب على الجداول الأكاديمية، ولولي الأمر فقط على `lesson_payments`.
4. **Migration 4:** تفعيل Triggers لتعيين دور `PARENT` / `STUDENT` بأمان وإرسال Push Notifications.

---

## 15. متطلبات Staging

- إنشاء فرع/بيئة Staging في Supabase لاختبار الـ Migrations وسياسات RLS قبل الإنتاج.
- اختبار سيناريو: ولي أمر واحد يتابع ابنين، كل ابن مرتبط بمدرسين مختلفين، مع التحقق من عزل البيانات بين العائلات وعزل المدفوعات عن حساب الطالب.
