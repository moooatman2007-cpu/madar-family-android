# MADAR FAMILY — مدار للأسرة

تطبيق Android للعائلة لمتابعة الأبناء وربط كل طالب بعدة مدرسين مستقلين.

MADAR FAMILY is an Android family application for parents and students, backed by the live TeacherHub Supabase project.

## المنتج | Product

- حساب ولي الأمر وحساب الطالب.
- متابعة عدة أبناء، وربط الطالب بعدة مدرسين.
- الحضور، الواجبات، الاختبارات والنتائج.
- المدفوعات حسب صلاحيات ولي الأمر.
- رسائل العائلة وإعلانات المدرسين.
- مرفقات خاصة عبر Supabase Storage.
- مركز إشعارات وOutbox في Backend.

## التقنية | Architecture

- Kotlin and Jetpack Compose
- Supabase Auth, PostgREST, PostgreSQL and RLS
- PostgreSQL RPCs and Supabase Edge Functions
- Supabase Storage with a private family attachment bucket
- Firebase Cloud Messaging (FCM) client token registration and message receiver

## التشغيل | Setup

1. افتح المستودع `moooatman2007-cpu/madar-family-android` في Android Studio أو اسحب آخر تغييرات `main`.
2. التطبيق مضبوط افتراضيًا للاتصال بمشروع الإنتاج `oknpfsvmopdsgsfbbdcs` باستخدام Supabase **publishable key** عامة مخصصة للعميل. لا تحتاج إلى إدخال مفتاح يدوي للبناء العادي.
3. إعداد Firebase Android العام موجود في `app/google-services.json` ويخص الحزمة `com.aistudio.madarfamily.xqrmkp` لتفعيل FCM. هذا الملف لا يحتوي على Service Account أو مفتاح خادم.
4. يمكن تجاوز إعداد الإنتاج محليًا عبر `SUPABASE_URL` و`SUPABASE_ANON_KEY` في Gradle properties أو environment أو `local.properties` أو `.env`.
5. لا تضع مطلقًا `SUPABASE_SERVICE_ROLE_KEY` أو كلمات مرور قاعدة البيانات أو مفاتيح Firebase الخاصة أو أسرار Cron داخل التطبيق.
6. شغّل `./gradlew testDebugUnitTest` ثم `./gradlew assembleDebug`.

## تسجيل ولي أمر حقيقي | Parent signup

1. من شاشة البداية اختر **إنشاء حساب ولي أمر**.
2. أدخل الاسم الكامل، بريدًا إلكترونيًا تملكه، كلمة مرور لا تقل عن 8 أحرف، ورقم الهاتف اختياري.
3. اضغط **إنشاء الحساب**، ثم افتح بريدك وخذ رمز التحقق OTP.
4. ارجع للتطبيق، اختر **لدي رمز تحقق مسبقًا**، أدخل الرمز ثم اضغط **تأكيد الرمز**.
5. بعد التحقق يتم حفظ كلمة المرور التي أدخلتها أثناء التسجيل، ثم تفتح جلسة ولي الأمر.
6. للحساب الموجود الذي لا يملك كلمة مرور، من شاشة الدخول اختر **التحقق برمز OTP**؛ يرسل التطبيق رمز دخول إلى البريد، وبعد التحقق يطلب إنشاء كلمة مرور جديدة للحساب نفسه.
7. لعرض بيانات الأبناء والمدرسين الفعلية، افتح **إضافة ابن وربط المدرسين** وأدخل كود الدعوة الصادر من تطبيق المدرس. إذا كان الابن موجودًا بالفعل في حسابك، اختره لإضافة مدرس آخر دون إنشاء ملف مكرر.

يُنشأ ملف ولي الأمر ودور `PARENT` وتفضيلات الإشعارات في قاعدة الإنتاج بواسطة مسار التسجيل المحمي وtrigger قاعدة البيانات. لا يضيف التطبيق أبناء أو مدرسين أو سجلات دراسية وهمية. الحساب الجديد يعرض حالات فارغة إلى أن يتم ربطه ببيانات مدرس حقيقية.

## Backend source

توجد migrations واختبارات SQL ووظائف Edge Functions داخل `supabase/`. لا تحتوي هذه الملفات على مفاتيح خادم أو بيانات اعتماد خاصة.

## الحالة الحالية | Current status

- اتصال التطبيق بـ Supabase production مُعد افتراضيًا؛ مستودعات البيانات تستخدم RPCs الحقيقية بعد تسجيل الدخول الموثق.
- أزرار دخول المعاينة التجريبية لا تظهر عند توفر اتصال Supabase الحقيقي.
- Firebase Messaging service وتسجيل FCM token مدمجان في Android، وdispatcher وجدولة Cron مفعّلان على الخادم.
- **استلام إشعار FCM على جهاز حقيقي لم يُعتمد بعد**؛ يلزم حساب ولي أمر فعلي مرتبط ببيانات مدرس وجهاز Android مسجل لاختبار الإرسال والوصول.

راجع [docs/PRODUCTION_SETUP.md](docs/PRODUCTION_SETUP.md) و[docs/MADAR_FAMILY_RELEASE_MANIFEST.md](docs/MADAR_FAMILY_RELEASE_MANIFEST.md) لحالة الإنتاج والتحقق.
