# MADAR FAMILY — PHASE 1: DATABASE FOUNDATION, FAMILY IDENTITY & SECURITY

> **حالة الإنتاج (`oknpfsvmopdsgsfbbdcs`):** محمي بالكامل (**READ-ONLY**). لم يتم تطبيق أي Migration أو تعديل أي جدول أو بيانات أو RLS أو Auth User على قاعدة الإنتاج.
> **بيئة التنفيذ والاختبار المعزولة:** تم تطبيق جميع الـ Migrations واختبارها فعلياً على قاعدة PostgreSQL 16 محلية معزولة (`madar_staging_test` داخل WSL Ubuntu) مع محاكاة دقيقة لجداول TeacherHub الأساسية (`auth.users`, `auth.uid()`, `teachers`, `organizations`, `organization_members`, `students`, `lesson_payments`) وأدوار Supabase (`anon`, `authenticated`, `service_role`).

---

## 1. ملفات Migrations المنشأة

1. [202612100001_madar_family_identity_tables.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100001_madar_family_identity_tables.sql) — جداول الهوية والربط العائلي.
2. [202612100002_madar_family_invitation_tables.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100002_madar_family_invitation_tables.sql) — جداول الدعوات وحماية التخمين (`rate limits`).
3. [202612100003_madar_family_constraints_and_indexes.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100003_madar_family_constraints_and_indexes.sql) — المفاتيح المركبة، الفهارس الفريدة والجزئية، وTriggers التوافق.
4. [202612100004_madar_family_security_helpers_and_rpcs.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100004_madar_family_security_helpers_and_rpcs.sql) — دوال التحقق الأمني وRPCs التعاقدية الآمنة.
5. [202612100005_madar_family_rls_policies.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100005_madar_family_rls_policies.sql) — سياسات RLS بأقل صلاحية لازمة.
6. [202612100006_madar_family_grants.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100006_madar_family_grants.sql) — ضبط `REVOKE` و `GRANT` على مستوى الجداول والأعمدة والدوال.

جميع الـ Migrations **Additive** بالكامل، بدون `DROP` أو `TRUNCATE`، ولا تعدّل أو تنقل أو تدمج أي بيانات حالية في `public.students`.

---

## 2. الجداول الجديدة والعلاقات والقيود

| الجدول | الغرض | المفاتيح والقيود الرئيسية |
|---|---|---|
| `public.parent_profiles` | ملفات أولياء الأمور (`id -> auth.users(id)`) | `status IN ('active','suspended')`؛ فهرس فريد جزئي `uq_parent_profiles_verified_phone` للهواتف الموثقة فقط؛ تقييد `UPDATE` على أعمدة (`full_name, phone, email`) فقط. |
| `public.family_students` | الهوية المركزية للابن على مستوى الأسرة (بدون `grade_id` واحد) | `student_user_id UNIQUE -> auth.users(id)` (اختياري)؛ `created_by_parent_id -> parent_profiles(id)`. لا يُنشأ إلا عبر دعوة موثقة. |
| `public.parent_student_links` | ربط عدة أبناء لولي أمر أو عدة أولياء أمور (الأب والأم) للابن | `UNIQUE (parent_id, family_student_id)`؛ `uq_parent_student_links_primary_active`؛ `relationship IN ('father','mother','guardian','other')`؛ صلاحيات `can_manage_links`, `can_view_payments`؛ `status IN ('active','pending','suspended','revoked')` مع Soft Revocation. |
| `public.student_teacher_links` | ربط `family_student` بسجل `public.students` عند كل مدرس | مفتاح خارجي مركب `FOREIGN KEY (teacher_student_id, teacher_id) REFERENCES public.students(id, teacher_id)`؛ Trigger يتحقق من تطابق `organization_id` ويرفض السجلات المحذوفة ناعماً؛ فهرس فريد جزئي `uq_student_teacher_links_exclusive_teacher_student` على `(teacher_student_id) WHERE status IN ('active','pending')` لمنع ربط سجل مدرس بأكثر من هوية عائلية. |
| `public.link_invitations` | دعوات المدرس لربط سجل طالب في `public.students` | يخزن `code_hash` (SHA-256 hex) فقط؛ مفتاح مركب `(teacher_student_id, teacher_id) -> students(id, teacher_id)`؛ `expires_at > created_at`؛ `status IN ('active','redeemed','expired','revoked','locked')`. لا يحتوي على اسم الطالب أو رقم ولي الأمر. |
| `public.student_account_invitations` | دعوات ينشئها ولي الأمر لربط حساب الطالب (`STUDENT`) بهوية `family_students` | يخزن `code_hash` فقط؛ مرتبط بـ `family_student_id` و `created_by_parent_id`؛ يمنع الطالب من ربط نفسه عشوائياً. |
| `public.invitation_attempt_rate_limits` | منع التخمين المتكرر (`Brute-force`) | يتتبع المحاولات الفاشلة لكل مستخدم ويغلق المحاولة 15 دقيقة بعد 5 محاولات فاشلة متتالية خلال 15 دقيقة. |
| `public.notification_preferences` | تفضيلات الإشعارات لكل مستخدم | Trigger `guard_notification_preferences_payments` يُجبر `payments_enabled = false` إذا لم يكن المستخدم ولي أمر نشطاً. |
| `public.madar_user_role_state` | حالة الدور النشط المحكومة من الخادم | لا يوجد `INSERT/UPDATE/DELETE` مباشر للمستخدم؛ يُحدّث فقط عبر `set_my_active_madar_role`. |

---

## 3. طريقة إنشاء هوية الطالب وربط المدرسين

1. **المدرس ينشئ دعوة (`create_student_link_invitation`)**: يتحقق الخادم من ملكية المدرس (أو عضو المنظمة المصرح له) لسجل `public.students`، يولّد كوداً عشوائياً قوياً من 12 محرفاً عبر `extensions.gen_random_bytes(12)`، يخزن `SHA-256` في `link_invitations.code_hash`، ويعيد الكود الخام مرة واحدة فقط.
2. **أول مدرس لولي الأمر (`redeem_student_link_code` مع `p_target_family_student_id = NULL`)**: داخل Transaction مع قفل `FOR UPDATE` على صف الدعوة، يتم التحقق من الصلاحية وعدم انتهاء الوقت وعدم استهلاكها، ثم إنشاء سجل واحد في `family_students`، وربط ولي الأمر في `parent_student_links` (`is_primary = true`)، وربط سجل المدرس في `student_teacher_links`، ووسم الدعوة كـ `redeemed`.
3. **ربط مدرس ثانٍ أو ثالث لنفس الطالب (`redeem_student_link_code` مع `p_target_family_student_id = <id>`)**: يمرر ولي الأمر معرّف الابن الموجود، فيتحقق الخادم عبر `can_parent_manage_family_student()` من صلاحية ولي الأمر على هذا الابن، ويربط سجل المدرس الجديد (`B` أو `C`) بنفس `family_students.id` دون إنشاء هوية جديدة أو دمج تلقائي بالاسم/الهاتف.

---

## 4. نموذج الأدوار والصلاحيات و RLS

- **تحديد الدور من الخادم (`get_my_madar_account_context()`)**:
  - لا يقرأ `user_metadata` ولا يثق بأي قيمة يرسلها تطبيق Android.
  - يشتق `available_roles` مباشرة من وجود سجل نشط في `parent_profiles` (`PARENT`) أو `family_students.student_user_id = auth.uid()` (`STUDENT`).
  - `set_my_active_madar_role(p_role)` يرفض أي دور غير موجود ضمن `available_roles` الخاصة بـ `auth.uid()`.
  - `register_parent_profile()` يرفض حسابات `STUDENT` المربوطة، و`redeem_student_account_invitation()` يرفض حسابات `PARENT` و`TEACHER`.
- **سياسات RLS وأمان `SECURITY DEFINER`**:
  - جميع الدوال الحساسة تستخدم `SECURITY DEFINER` مع `SET search_path = public, extensions, pg_temp`، وأسماء جداول مؤهلة بالكامل (`public.*`)، والتحقق من `auth.uid()`.
  - تم سحب صلاحيات `PUBLIC` و`anon` من جميع الجداول والدوال الجديدة.
  - لم تُفتح أي سياسة `SELECT` عامة لـ `PARENT` أو `STUDENT` على الجداول الأكاديمية أو `lesson_payments`. (القراءة الأكاديمية المفصلة ستتم عبر RPCs محكومة الحقول في المرحلة الثانية).

---

## 5. نتائج الاختبارات على البيئة المعزولة

- **ملف الاختبار:** [phase1_rls_and_identity_qa.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/tests/phase1_rls_and_identity_qa.sql)
- **بيئة الاختبار:** PostgreSQL 16 محلية (`madar_staging_test`) — **0 تعديل على `oknpfsvmopdsgsfbbdcs`**.
- **النتيجة:** نجاح **13/13** اختباراً فعلياً باستخدام تبديل جلسات المستخدمين (`SET LOCAL ROLE authenticated` + `request.jwt.claim.sub`):
  1. ولي أمر واحد يملك عدة أبناء (`children_count = 2`).
  2. الأب والأم مرتبطان بالابن نفسه بصلاحيات محددة (`can_manage_links = false` للأم ومنعها من تعديل الروابط).
  3. طالب واحد مرتبط بـ 3 مدرسين (`A`, `B`, `C`) تحت هوية `family_students` واحدة.
  4. منع ربط سجل `students.id` واحد بأكثر من هوية عائلية.
  5. رفض الأكواد المنتهية (`EXPIRED`).
  6. رفض إعادة استخدام كود مستخدم (`INVITATION_REDEEMED`).
  7. تخزين `SHA-256` فقط للكود القوي + تفعيل قفل التخمين المتكرر (`RATE_LIMITED`) بعد 5 محاولات فاشلة.
  8. الطالب يرى هويته وروابطه فقط ولا يرى بيانات أخيه.
  9. المدرس A معزول تماماً عن بيانات وروابط المدرس B.
  10. ولي الأمر الآخر يرى أبناءه المرتبطين فقط.
  11. الطالب ممنوع من `lesson_payments` ويُفرض `payments_enabled = false` في `notification_preferences`.
  12. منع تزوير الدور أو التبديل إلى `PARENT`/`STUDENT` غير مرتبط بالحساب، ومنع تداخل حساب الطالب والوالد.
  13. منع إنشاء `family_students` أو تعديل الأعمدة المحمية (`parent_profiles.status`) مباشرة خارج الـ RPCs.

> [!NOTE]
> أثناء الاختبار الحقيقي تم اكتشاف وإصلاح نقطة حرجة: استدعاء `RAISE EXCEPTION` بعد `record_failed_invitation_attempt` كان يتسبب في Rollback لعداد المحاولات الفاشلة، لذا تم تحويل `redeem_student_link_code` و`redeem_student_account_invitation` لإرجاع نتيجة مهيكلة (`success, error_code, error_message`) عند أخطاء الكود بحيث يتم حفظ عداد المحاولات والقفل الأمني فعلياً في قاعدة البيانات.

---

## 6. متطلبات Staging وما لم يُختبر بعد

1. **ملاحظة حرجة قبل النشر على Staging سحابي مشترك مع تطبيق المدرس:** الدالة الحالية `public.handle_new_user()` على `oknpfsvmopdsgsfbbdcs` تُنشئ سجل `teachers` و`grades` افتراضياً لكل مستخدم جديد في `auth.users`. يجب تحديثها في بيئة Staging (باستخدام `raw_app_meta_data->>'account_origin'` المعيّن من الخادم/Edge Function) حتى لا يُنشأ سجل مدرس عند تسجيل ولي أمر أو طالب.
2. **ما لم يُختبر بعد:**
   - لم يُطبق أي Migration على مشروع Supabase سحابي (`oknpfsvmopdsgsfbbdcs` محمي Read-Only، وDocker Desktop المحلي لم يكن مفعّلاً لتشغيل حاوية GoTrue/PostgREST الكاملة، لذا استُخدمت محاكاة `auth.uid()` و`authenticated` على PostgreSQL 16 محلياً).
   - مطلوب إنشاء مشروع/فرع **Supabase Staging** وربطه ببيئة اختبار حقيقية لتطبيق الـ Migrations الستة واختبار تدفق JWT الكامل عبر PostgREST وGoTrue قبل الانتقال إلى المرحلة الثانية.
