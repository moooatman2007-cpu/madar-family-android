# MADAR FAMILY — PHASE 2: COMPLETE BACKEND SERVICES, AUTHENTICATION & NOTIFICATION ENGINE

---

## 1. Auth Architecture
- **فصل الهويات على مستوى الخادم (`Server-Controlled`)**:
  - مسار تسجيل الأسر يمر عبر Edge Function [madar-family-auth-signup](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/functions/madar-family-auth-signup/index.ts) باستخدام `auth.admin.createUser` لضبط `raw_app_meta_data`:
    - ولي الأمر: `{"account_origin": "madar_family", "family_signup_intent": "PARENT"}`
    - الطالب: `{"account_origin": "madar_family", "family_signup_intent": "STUDENT"}` (بعد التحقق المسبق من صلاحية `student_account_invitations`).
  - تطبيق Android لا يملك `SERVICE_ROLE_KEY` ولا يستطيع تعديل `app_metadata` أو تزوير دوره.
  - تحديد السياق الفعلي عند كل جلسة يتم عبر `get_my_madar_account_context()` / `get_parent_account_context()` / `get_student_account_context()`.

## 2. `handle_new_user()` Changes
- تم تحديث الدالة في [202612100007_madar_family_handle_new_user_fix.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100007_madar_family_handle_new_user_fix.sql):
  - **حساب المدرس (`account_origin` غائب أو `'teacher'`)**: ينفذ المسار الأصلي كاملاً (`public.teachers` + `public.grades` الافتراضية) دون أي كسر لتطبيق المدرس.
  - **حساب ولي الأمر (`madar_family` + `PARENT`)**: لا يُنشئ `teachers` ولا `grades`؛ يُجهّز `parent_profiles` و`notification_preferences` و`madar_user_role_state('PARENT')`.
  - **حساب الطالب (`madar_family` + `STUDENT`)**: لا يُنشئ `teachers` ولا `grades`؛ يُنشئ `notification_preferences(payments_enabled = false)` وينتظر إتمام ربطه بـ `family_students` عبر `redeem_student_account_invitation()`.
  - تجاهل تام لـ `raw_user_meta_data` عند تحديد الدور أو الأصل.

## 3. Parent RPCs
تم تنفيذ جميع وظائف ولي الأمر في [202612100010_madar_family_parent_rpcs.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100010_madar_family_parent_rpcs.sql) و[202612100012_madar_family_announcements_messaging_rpcs.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100012_madar_family_announcements_messaging_rpcs.sql):
- **الملف والسياق:** `get_parent_account_context`, `get_parent_profile`, `update_parent_profile`, `get_notification_preferences`, `update_notification_preferences`, `register_fcm_token`.
- **الأبناء والملخصات:** `get_parent_children`, `get_parent_child_profile`, `get_parent_child_teachers`, `get_parent_child_summary`, `get_parent_child_activity`, `get_parent_pending_links`, `get_parent_link_status`, `get_parent_dashboard_summary`.
- **الحضور والواجبات:** `get_parent_attendance`, `get_parent_attendance_summary`, `get_parent_homework`, `get_parent_homework_details`, `get_parent_homework_summary` (مع احتساب `OVERDUE` ديناميكياً لقيود `homework.status` الفعلية `PENDING / COMPLETED / NOT_COMPLETED`).
- **الاختبارات والتسميع والتقارير:** `get_parent_exams`, `get_parent_exam_details`, `get_parent_recitations`, `get_parent_monthly_reports`, `get_parent_academic_progress`, `get_parent_child_reports`, `get_parent_family_summary_report`.
- **المدفوعات (لولي الأمر ذي `can_view_payments = true` فقط):** `get_parent_payments`, `get_parent_payment_summary` (مفصّلة لكل مدرس دون خلط أرصدة المدرسين).
- **المدرسون والجدول:** `get_parent_teachers`, `get_parent_teacher_details`, `get_parent_teacher_schedule`, `get_parent_child_group_details`, `get_parent_schedule`, `get_parent_daily_schedule` (باستخدام `DISTINCT ON` لمنع تكرار الحصة).

## 4. Student RPCs
في [202612100011_madar_family_student_rpcs.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100011_madar_family_student_rpcs.sql):
- API منفصل تماماً يستمد `family_student_id` حصرياً من `family_students.student_user_id = auth.uid()` ولا يقبل `student_id` من العميل:
  - `get_student_account_context`, `get_student_profile`, `get_student_dashboard_summary`, `get_student_teachers`, `get_student_teacher_details`, `get_student_attendance`, `get_student_homework`, `get_student_homework_details`, `get_student_exams`, `get_student_exam_details`, `get_student_recitations`, `get_student_schedule`, `get_student_announcements`, `get_student_notifications`, `get_student_academic_progress`, `get_student_learning_materials`.
- **لا توجد أي دالة مدفوعات للطالب نهائياً.**

## 5. Teacher Invitation APIs
- `create_student_link_invitation(p_teacher_student_id, p_ttl_hours)` و`revoke_link_invitation(p_invitation_id)` من المرحلة الأولى (SHA-256 hash فقط، صلاحية زمنية، استخدام مرة واحدة، منع استهداف طلاب مدرس آخر، عدم كشف PII).
- `redeem_student_link_code(...)` يدعم ربط مدرس أول (إنشاء `family_students`) أو ربط مدرس ثانٍ/ثالث (`p_target_family_student_id`) بنفس الهوية دون دمج تلقائي بالاسم أو الهاتف.

## 6. Student Account APIs
- `create_student_account_invitation(p_family_student_id, p_ttl_hours)` (بواسطة ولي الأمر المخول فقط).
- `redeem_student_account_invitation(p_code)` يربط `family_students.student_user_id` بـ `auth.uid()` مرة واحدة فقط، ويمنع حسابات `PARENT`/`TEACHER` من التحول إلى `STUDENT`.

## 7. Announcements System
في [202612100008_madar_family_announcements_and_messaging.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100008_madar_family_announcements_and_messaging.sql) و[202612100012](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100012_madar_family_announcements_messaging_rpcs.sql):
- جداول: `teacher_announcements`, `teacher_announcement_targets` (نطاقات: `all_teacher_students`, `selected_group`, `selected_students` بمفاتيح أجنبية مركبة تمنع استهداف طلاب مدرس آخر).
- دوال المدرس: `create_teacher_announcement`, `update_teacher_announcement`, `publish_teacher_announcement`, `archive_teacher_announcement`, `get_teacher_announcement_recipients`.
- دوال الأسرة: `get_parent_announcements`, `get_student_announcements`.

## 8. Messaging System
- جداول: `family_message_threads`, `family_messages`, `family_message_attachments` (مع قيود نوع MIME والحجم حتى 5MB ومنع Path Traversal).
- دوال: `create_family_message_thread`, `get_parent_message_threads`, `get_student_message_threads`, `get_teacher_message_threads`, `get_family_thread_messages`, `send_family_message`, `send_teacher_reply`, `mark_family_message_read`.
- الطالب لا يرسل ولا يقرأ المحادثات إلا إذا كانت `allow_student_participation = true` بموافقة ولي الأمر.
- **ملاحظة Storage:** يجب إنشاء Private Bucket باسم `family-message-attachments` مع Storage Policies وSigned URLs قصيرة المدة عند النشر على Staging السحابي.

## 9. Family Notifications
في [202612100009_madar_family_notifications_and_outbox.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100009_madar_family_notifications_and_outbox.sql):
- منفصلة تماماً عن `public.notifications` (نظام WAHA WhatsApp لم يُمس).
- تدعم الأحداث التسعة (`ATTENDANCE_RECORDED`, `HOMEWORK_CREATED`, `EXAM_CREATED`, `EXAM_RESULT_PUBLISHED`, `RECITATION_RECORDED`, `MONTHLY_REPORT_PUBLISHED`, `ANNOUNCEMENT_PUBLISHED`, `LESSON_PAYMENT_RECORDED`, `FAMILY_MESSAGE_RECEIVED`).
- تحترم `notification_preferences` وتمنع وصول إشعارات المدفوعات إلى الطالب وتخفي المبالغ المالية عن Lock Screen Preview.

## 10. Transactional Outbox
- Triggers على `attendance`, `homework`, `exams`, `recitations`, `monthly_reports`, `lesson_payments` وربط `publish_teacher_announcement` و`send_teacher_reply` تُدرج الإشعار ورسالة الـ Outbox في نفس المعاملة باستخدام `dedupe_key` فريد.
- Worker يدعم `FOR UPDATE SKIP LOCKED` عبر `claim_family_notification_outbox_batch` و`complete_family_notification_outbox_item` مع Lease Expiration وExponential Backoff حتى 5 محاولات ثم `DEAD_LETTER`.

## 11. FCM Edge Function
- تم إنشاء [dispatch-family-notifications](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/functions/dispatch-family-notifications/index.ts):
  - يصدر Access Token عبر RS256 JWT من `FCM_SERVICE_ACCOUNT_JSON`.
  - يرسل عبر FCM HTTP v1، يعطّل التوكنات المنتهية (`UNREGISTERED` / `INVALID_ARGUMENT`) في `push_notification_tokens`، ويسجل نتائج التوصيل وإعادة المحاولة.
- دالة تسجيل التوكن الآمنة: `register_fcm_token(p_device_token, p_platform)`.

## 12. RLS and Grants
في [202612100013_madar_family_phase2_rls_and_grants.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100013_madar_family_phase2_rls_and_grants.sql):
- تفعيل RLS على جميع الجداول الجديدة، سحب `PUBLIC` و`anon`، قصر `family_notification_outbox` على `service_role` فقط، وتطبيق `SET search_path = public, pg_temp` على جميع دوال `SECURITY DEFINER`.

## 13. Indexes
في [202612100014_madar_family_performance_indexes.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/migrations/202612100014_madar_family_performance_indexes.sql) بالإضافة إلى فهارس 0003 و0008 و0009 لتغطية `(student_id, teacher_id, date DESC)` وفهارس الـ Outbox والإشعارات غير المقروءة.

## 14. Performance Tests (`EXPLAIN ANALYZE`)
تم تشغيل `EXPLAIN (ANALYZE, BUFFERS)` في `madar_staging_test`:
- `get_parent_dashboard_summary()`: Execution Time `0.846 ms` (`shared hit=39`).
- `get_parent_attendance(NULL, ..., 30, 0)`: Execution Time `1.008 ms` (`shared hit=19`).
- `get_parent_notifications(30, 0)`: Execution Time `0.103 ms` (`shared hit=5`).

## 15. Integration Tests
تم اجتياز مجموعتي الاختبار بالكامل بعد تطبيق جميع Migrations (0001..0014) على قاعدة `madar_staging_test`:
- [phase1_rls_and_identity_qa.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/tests/phase1_rls_and_identity_qa.sql): نجاح جميع اختبارات الهوية والدعوات وRLS (13/13).
- [phase2_services_and_security_qa.sql](file:///c:/Users/SourcesNet/Downloads/مدار-للأسرة/supabase/tests/phase2_services_and_security_qa.sql): نجاح اختبارات `handle_new_user` (معلم/ولي أمر/طالب ومنع تزوير `user_metadata`)، تجميع 3 مدرسين، الإعلانات، المحادثات، الإشعارات، خصوصية المدفوعات، Outbox Claim/Complete، وعزل الصلاحيات.

## 16. Errors and Limitations (ما لم يُختبر سحابياً)
- **GoTrue HTTP / PostgREST HTTP / Deno Edge Functions Runtime**: لأن Docker Desktop لم يكن مفعّلاً على الجهاز المحلي ولم توجد بيئة Supabase Staging سحابية مربوطة، تم اختبار المنطق وقواعد البيانات و`auth.uid()` و`authenticated` على PostgreSQL 16 محلياً، ولم يتم تشغيل حاوية GoTrue أو نشر الـ Edge Functions فعلياً بعد.
- **FCM Live Push Delivery**: يتطلب تهيئة سر `FCM_SERVICE_ACCOUNT_JSON` لبيئة Staging عند النشر (مصنّف كـ Pending FCM Configuration).
- **Realtime**: `supabase_realtime` غير مفعّل حالياً على الجداول الأكاديمية في الإنتاج (0 tables)؛ يُوصى بالاعتماد على Poll/Refresh منضبط + FCM Push بدلاً من فتح Realtime على الجداول الأكاديمية.

## 17. Supabase Secrets Required (Server-Side Only)
- `SUPABASE_URL` (تلقائي في Edge Functions)
- `SUPABASE_ANON_KEY` (تلقائي في Edge Functions)
- `SUPABASE_SERVICE_ROLE_KEY` (تلقائي في Edge Functions — **يُحظر وضعه في Android**)
- `FCM_SERVICE_ACCOUNT_JSON` (مطلوب إضافته عبر Supabase Secrets لـ `dispatch-family-notifications`)

## 18. Teacher App Integration Requirements (مستقبلاً — لم يُعدّل في هذه المرحلة)
لتفعيل المزايا التفاعلية من تطبيق المدرس دون تغيير سلوكه الحالي:
1. استدعاء `create_student_link_invitation(student_id, ttl_hours)` وعرض الكود/QR لولي الأمر.
2. استخدام `create_teacher_announcement` / `publish_teacher_announcement` لنشر إعلانات المجموعات والطلاب.
3. استخدام `get_teacher_message_threads` و`send_teacher_reply` للرد على استفسارات أولياء الأمور.
4. ملاحظة: إشعارات الحضور والواجبات والاختبارات والتسميع والتقارير والمدفوعات تُولد **تلقائياً عبر Triggers** دون أي تعديل في كود تطبيق المدرس.

## 19. Migration Status
- Migrations `202612100001` إلى `202612100014`: **مطبقة ومختبرة بنجاح على البيئة المحلية المعزولة `madar_staging_test`**.
- **لم يُطبق أي Migration على Production (`oknpfsvmopdsgsfbbdcs`).**

## 20. Environment Tested
- PostgreSQL 16.16 محلي معزول (`madar_staging_test` داخل WSL Ubuntu) مع محاكاة جداول TeacherHub و`auth.uid()` و`authenticated`/`service_role`.

## 21. Production Status
- المشروع `oknpfsvmopdsgsfbbdcs` (`TeacherHub`) بقي **READ-ONLY 100%** ولم يتعرض لأي تعديل أو كتابة أو إرسال إشعارات.
