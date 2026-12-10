# MADAR FAMILY — مدار للأسرة

تطبيق Android للعائلة لمتابعة الأبناء وربط كل طالب بعدة مدرسين مستقلين.

MADAR FAMILY is an Android family application for parents and students, backed by Supabase and PostgreSQL.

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

## التشغيل | Setup

1. افتح المشروع في Android Studio.
2. انسخ `.env.example` إلى إعدادات محلية آمنة عند الحاجة؛ لا ترفع `.env`.
3. اضبط `SUPABASE_URL` و`SUPABASE_ANON_KEY` كإعدادات عميل عامة ومقيّدة، ولا تستخدم Service Role Key داخل التطبيق.
4. راجع [docs/PRODUCTION_SETUP.md](docs/PRODUCTION_SETUP.md) لإعداد Supabase وEdge Functions.
5. شغّل `./gradlew testDebugUnitTest` ثم `./gradlew assembleDebug`.

## Backend source

توجد migrations من 001 إلى 016، واختبارات SQL، ووظيفتا Edge Functions داخل `supabase/`. لا تحتوي هذه الملفات على أسرار إنتاجية.

## الحالة الحالية | Current status

تم نشر والتحقق من Backend الإنتاجي، لكن Family Cron وFCM الحقيقي واختبارات الأجهزة الحية مؤجلة. تكامل FCM داخل تطبيق Android نفسه مؤجل لمرحلة لاحقة، ولا يُعد التطبيق مكتمل الإشعارات الفورية حاليًا.

See [docs/MADAR_FAMILY_RELEASE_MANIFEST.md](docs/MADAR_FAMILY_RELEASE_MANIFEST.md) and [docs/PRODUCTION_SETUP.md](docs/PRODUCTION_SETUP.md) for the exact readiness state.
