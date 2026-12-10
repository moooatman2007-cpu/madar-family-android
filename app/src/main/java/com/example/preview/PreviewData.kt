package com.example.preview

import com.example.domain.model.*

/**
 * Isolated Preview Data strictly for UI design preview & interactive preview mode.
 * Never wired into production backend paths.
 */
object MadarPreviewData {

    val parentAccount = ParentAccount(
        id = "parent_01",
        fullName = "وليد عبد الله المنصور",
        email = "waleed.mansour@example.com",
        phone = "0554321987",
        roleLabel = "ولي أمر • حساب أسري موحد",
        isPreviewMode = true,
    )

    val studentProfiles: Map<String, StudentProfileSummary> = mapOf(
        "child_ahmed" to StudentProfileSummary(
            id = "child_ahmed",
            fullName = "أحمد المنصور",
            email = "ahmed.mansour@student.madar.example",
            studentCode = "STD-2026-104",
            gradeLevel = "الصف الثاني الإعدادي",
            schoolName = "مدارس النخبة الأهلية",
            avatarColorIndex = 0,
            trackingStatus = TrackingStatus.NEW_UPDATES,
            teachersCount = 3,
            pendingHomeworkCount = 2,
            upcomingExamsCount = 2,
            todayAttendanceLabel = "حاضر في حصتي اليوم",
            isPreviewMode = true,
        ),
        "child_mohammed" to StudentProfileSummary(
            id = "child_mohammed",
            fullName = "محمد المنصور",
            email = "mohammed.mansour@student.madar.example",
            studentCode = "STD-2026-208",
            gradeLevel = "الصف الخامس الابتدائي",
            schoolName = "مدارس النخبة الأهلية",
            avatarColorIndex = 1,
            trackingStatus = TrackingStatus.ON_TRACK,
            teachersCount = 2,
            pendingHomeworkCount = 1,
            upcomingExamsCount = 1,
            todayAttendanceLabel = "حاضر اليوم",
            isPreviewMode = true,
        ),
        "child_sara" to StudentProfileSummary(
            id = "child_sara",
            fullName = "سارة المنصور",
            email = "sara.mansour@student.madar.example",
            studentCode = "STD-2026-312",
            gradeLevel = "الصف الثالث الابتدائي",
            schoolName = "مدارس النخبة الابتدائية",
            avatarColorIndex = 5,
            trackingStatus = TrackingStatus.NEEDS_ATTENTION,
            teachersCount = 1,
            pendingHomeworkCount = 1,
            upcomingExamsCount = 1,
            todayAttendanceLabel = "حصة قادمة الساعة 4:00 م",
            isPreviewMode = true,
        ),
    )

    val children = listOf(
        ChildStudent(
            id = "child_ahmed",
            fullName = "أحمد المنصور",
            gradeLevel = "الصف الثاني الإعدادي",
            schoolName = "مدارس النخبة الأهلية",
            avatarColorIndex = 0,
            trackingStatus = TrackingStatus.NEW_UPDATES,
            teachersCount = 3,
            pendingHomeworkCount = 2,
            upcomingExamsCount = 2,
            todayAttendanceLabel = "حاضر في حصتي اليوم",
            absenceCountThisMonth = 1,
            lastActivityText = "أضاف أ. طارق السالم واجب المعادلات الخطية",
        ),
        ChildStudent(
            id = "child_mohammed",
            fullName = "محمد المنصور",
            gradeLevel = "الصف الخامس الابتدائي",
            schoolName = "مدارس النخبة الأهلية",
            avatarColorIndex = 1,
            trackingStatus = TrackingStatus.ON_TRACK,
            teachersCount = 2,
            pendingHomeworkCount = 1,
            upcomingExamsCount = 1,
            todayAttendanceLabel = "حاضر اليوم",
            absenceCountThisMonth = 0,
            lastActivityText = "رصد أ. خالد الدوسري نتيجة نشاط العلوم",
        ),
        ChildStudent(
            id = "child_sara",
            fullName = "سارة المنصور",
            gradeLevel = "الصف الثالث الابتدائي",
            schoolName = "مدارس النخبة الابتدائية",
            avatarColorIndex = 5,
            trackingStatus = TrackingStatus.NEEDS_ATTENTION,
            teachersCount = 1,
            pendingHomeworkCount = 1,
            upcomingExamsCount = 1,
            todayAttendanceLabel = "حصة قادمة الساعة 4:00 م",
            absenceCountThisMonth = 1,
            lastActivityText = "تنبيه من أ. نورة الشهري حول واجب القراءة",
        ),
    )

    val teachers = listOf(
        // Ahmed's 3 Teachers
        TeacherLink(
            id = "teacher_math_a",
            studentId = "child_ahmed",
            teacherName = "أ. طارق السالم",
            subjectName = "الرياضيات",
            groupName = "مجموعة التفوق (أ)",
            nextSessionLabel = "اليوم • 5:00 مساءً",
            lastUpdateLabel = "أضاف واجب المعادلات الخطية قبل ساعتين",
            newHomeworkCount = 1,
            accentIndex = 0,
            scheduleSummary = "الأحد والثلاثاء • 5:00 - 6:15 م",
            roomOrPlatformLabel = "قاعة رقم 4 • حضورياً",
            bioNote = "متابعة الجبر والهندسة للمرحلة الإعدادية مع تدريبات أسبوعية.",
            isMessagingEnabled = false,
        ),
        TeacherLink(
            id = "teacher_eng_b",
            studentId = "child_ahmed",
            teacherName = "أ. سلمى الخطيب",
            subjectName = "اللغة الإنجليزية",
            groupName = "مجموعة المهارات (ب)",
            nextSessionLabel = "غدًا • 4:30 مساءً",
            lastUpdateLabel = "نشرت موعد اختبار القراءة القصيرة",
            newHomeworkCount = 1,
            accentIndex = 1,
            scheduleSummary = "الإثنين والأربعاء • 4:30 - 5:30 م",
            roomOrPlatformLabel = "بث تفاعلي مباشر",
            bioNote = "تطوير مهارات الاستماع والتعبير والقواعد الأساسية.",
            isMessagingEnabled = false,
        ),
        TeacherLink(
            id = "teacher_quran_c",
            studentId = "child_ahmed",
            teacherName = "الشيخ عبد الرحمن القاسم",
            subjectName = "القرآن الكريم",
            groupName = "حلقة الإتقان (ج)",
            nextSessionLabel = "الخميس • 6:00 مساءً",
            lastUpdateLabel = "تم تسميع سورة الملك بإتقان",
            newHomeworkCount = 0,
            accentIndex = 4,
            scheduleSummary = "الأحد والخميس • 6:00 - 7:00 م",
            roomOrPlatformLabel = "مسجد الحي / حلقة الإتقان",
            bioNote = "حفظ وتلاوة وتطبيق أحكام التجويد العملية.",
            isMessagingEnabled = false,
        ),
        // Mohammed's 2 Teachers
        TeacherLink(
            id = "teacher_sci_d",
            studentId = "child_mohammed",
            teacherName = "أ. خالد الدوسري",
            subjectName = "العلوم",
            groupName = "مجموعة الاستكشاف (د)",
            nextSessionLabel = "اليوم • 4:00 مساءً",
            lastUpdateLabel = "رفع ملخص تجربة الدوائر الكهربائية",
            newHomeworkCount = 1,
            accentIndex = 2,
            scheduleSummary = "الأحد والأربعاء • 4:00 - 5:00 م",
            roomOrPlatformLabel = "مختبر العلوم 2",
            bioNote = "تجارب عملية ومفاهيم العلوم للمرحلة الابتدائية.",
            isMessagingEnabled = false,
        ),
        TeacherLink(
            id = "teacher_math_e",
            studentId = "child_mohammed",
            teacherName = "أ. ماجد العتيبي",
            subjectName = "الرياضيات",
            groupName = "مجموعة البناء (هـ)",
            nextSessionLabel = "الثلاثاء • 4:00 مساءً",
            lastUpdateLabel = "أتم الطالب حل ورقة الكسور الاعتيادية",
            newHomeworkCount = 0,
            accentIndex = 3,
            scheduleSummary = "الثلاثاء والخميس • 4:00 - 5:00 م",
            roomOrPlatformLabel = "قاعة رقم 2",
            bioNote = "تأسيس الحساب والكسور وحل المسائل اللفظية.",
            isMessagingEnabled = false,
        ),
        // Sara's 1 Teacher
        TeacherLink(
            id = "teacher_arab_f",
            studentId = "child_sara",
            teacherName = "أ. نورة الشهري",
            subjectName = "اللغة العربية",
            groupName = "مجموعة التأسيس (و)",
            nextSessionLabel = "اليوم • 4:00 مساءً",
            lastUpdateLabel = "ملاحظة: مراجعة الإملاء والهمزات",
            newHomeworkCount = 1,
            accentIndex = 5,
            scheduleSummary = "الأحد والثلاثاء • 4:00 - 5:00 م",
            roomOrPlatformLabel = "قاعة البراعم 1",
            bioNote = "إتقان القراءة السليمة والإملاء والتعبير المبكر.",
            isMessagingEnabled = false,
        ),
    )

    val activities = listOf(
        ActivityEvent("act_1", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", "واجب جديد", "تم إضافة واجب: حل تمارين المعادلات الخطية", "منذ ساعتين", NotificationDestination.HOMEWORK),
        ActivityEvent("act_2", "child_ahmed", "أحمد المنصور", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "حضور", "تم تسجيل حضور حصة التلاوة والتجويد", "أمس • 6:15 م", NotificationDestination.ATTENDANCE),
        ActivityEvent("act_3", "child_ahmed", "أحمد المنصور", "teacher_eng_b", "أ. سلمى الخطيب", "إعلان", "تحديد موعد اختبار القراءة والفهم", "أمس • 3:00 م", NotificationDestination.ANNOUNCEMENTS),
        ActivityEvent("act_4", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", "نتيجة اختبار", "ظهرت نتيجة الاختبار الشهري الأول: 19 / 20", "قبل 3 أيام", NotificationDestination.EXAMS),
        ActivityEvent("act_5", "child_ahmed", "أحمد المنصور", "teacher_eng_b", "أ. سلمى الخطيب", "مدفوعات", "مستحق رسوم شهر ديسمبر (بانتظار التأكيد)", "قبل 4 أيام", NotificationDestination.PAYMENTS),
        ActivityEvent("act_6", "child_mohammed", "محمد المنصور", "teacher_sci_d", "أ. خالد الدوسري", "نتيجة اختبار", "ظهرت نتيجة نشاط الدوائر الكهربائية: 18 / 20", "منذ 4 ساعات", NotificationDestination.EXAMS),
        ActivityEvent("act_7", "child_mohammed", "محمد المنصور", "teacher_math_e", "أ. ماجد العتيبي", "حضور", "تم تسجيل الحضور في حصة الكسور", "أمس • 4:10 م", NotificationDestination.ATTENDANCE),
        ActivityEvent("act_8", "child_sara", "سارة المنصور", "teacher_arab_f", "أ. نورة الشهري", "واجب جديد", "تم إضافة واجب: قراءة نص الحديقة وإملاء 5 جمل", "منذ ساعة", NotificationDestination.HOMEWORK),
    )

    val upcomingItems = listOf(
        UpcomingScheduleItem("up_1", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", "حصة حل معادلات الدرجة الأولى", "اليوم • 5:00 م", false, 0),
        UpcomingScheduleItem("up_2", "child_ahmed", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", "اختبار قصير في القراءة والمفردات", "الأربعاء • 4:30 م", true, 1),
        UpcomingScheduleItem("up_3", "child_mohammed", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", "حصة تطبيق عملي: المغناطيسية", "اليوم • 4:00 م", false, 2),
        UpcomingScheduleItem("up_4", "child_sara", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", "اختبار إملاء قصير", "الثلاثاء • 4:00 م", true, 5),
    )

    val attendanceRecords = listOf(
        AttendanceRecord("att_1", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "8 ديسمبر", "2026-12", "درس المعادلات الخطية", AttendanceStatus.PRESENT),
        AttendanceRecord("att_2", "child_ahmed", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", 1, "7 ديسمبر", "2026-12", "حصة المحادثة الأسبوعية", AttendanceStatus.PRESENT),
        AttendanceRecord("att_3", "child_ahmed", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "القرآن الكريم", 4, "6 ديسمبر", "2026-12", "تسميع سورة الملك", AttendanceStatus.PRESENT),
        AttendanceRecord("att_4", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "3 ديسمبر", "2026-12", "مراجعة الهندسة", AttendanceStatus.LATE, notes = "تأخر 10 دقائق"),
        AttendanceRecord("att_5", "child_ahmed", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", 1, "1 ديسمبر", "2026-12", "ورشة القراءة", AttendanceStatus.ABSENT, absenceReason = "موعد طبي مسجل مسبقًا"),
        AttendanceRecord("att_6", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "24 نوفمبر", "2026-11", "الجبر التطبيقي", AttendanceStatus.PRESENT),
        AttendanceRecord("att_7", "child_mohammed", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", 2, "8 ديسمبر", "2026-12", "تجربة المصباح والدائرة", AttendanceStatus.PRESENT),
        AttendanceRecord("att_8", "child_mohammed", "teacher_math_e", "أ. ماجد العتيبي", "الرياضيات", 3, "6 ديسمبر", "2026-12", "جمع الكسور", AttendanceStatus.PRESENT),
        AttendanceRecord("att_9", "child_sara", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", 5, "7 ديسمبر", "2026-12", "حروف المد والهمزات", AttendanceStatus.EXCUSED, absenceReason = "ظرف عائلي بعذر"),
        AttendanceRecord("att_10", "child_sara", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", 5, "3 ديسمبر", "2026-12", "القراءة الجهرية", AttendanceStatus.PRESENT),
    )

    val homeworkTasks = listOf(
        HomeworkTask(
            id = "hw_1",
            studentId = "child_ahmed",
            studentName = "أحمد المنصور",
            teacherId = "teacher_math_a",
            teacherName = "أ. طارق السالم",
            subjectName = "الرياضيات",
            accentIndex = 0,
            title = "حل تمارين المعادلات الخطية (ص 42)",
            shortDescription = "حل المسائل من 1 إلى 8 في الدفتر مع توضيح الخطوات.",
            instructions = "يرجى كتابة كل خطوة جبرية بوضوح ومراجعة التحقق من الناتج قبل الحصة القادمة.",
            dueDateLabel = "اليوم • 8:00 م",
            createdAtLabel = "أمس • 6:30 م",
            status = HomeworkStatus.TODAY,
            attachments = listOf("ورقة_عمل_المعادلات.pdf"),
            supportsSubmission = false,
        ),
        HomeworkTask(
            id = "hw_2",
            studentId = "child_ahmed",
            studentName = "أحمد المنصور",
            teacherId = "teacher_eng_b",
            teacherName = "أ. سلمى الخطيب",
            subjectName = "اللغة الإنجليزية",
            accentIndex = 1,
            title = "كتابة فقرة قصيرة عن الهوايات",
            shortDescription = "كتابة 6 جمل سليمة باستخدام زمن المضارع البسيط.",
            instructions = "استخدام علامات الترقيم الصحيحة وإدراج 4 مفردات من الوحدة الثالثة.",
            dueDateLabel = "غدًا • 4:00 م",
            createdAtLabel = "قبل يومين",
            status = HomeworkStatus.UPCOMING,
            attachments = listOf("قائمة_المفردات.pdf"),
            supportsSubmission = false,
        ),
        HomeworkTask(
            id = "hw_3",
            studentId = "child_ahmed",
            studentName = "أحمد المنصور",
            teacherId = "teacher_quran_c",
            teacherName = "الشيخ عبد الرحمن القاسم",
            subjectName = "القرآن الكريم",
            accentIndex = 4,
            title = "مراجعة سورة الملك (الآيات 1 - 15)",
            shortDescription = "قراءة متصلة مع مراعاة أحكام النون الساكنة.",
            instructions = "الاستماع لقارئ متقن قبل التسميع في حلقة الخميس.",
            dueDateLabel = "أُنجز في 6 ديسمبر",
            createdAtLabel = "قبل 5 أيام",
            status = HomeworkStatus.COMPLETED,
        ),
        HomeworkTask(
            id = "hw_4",
            studentId = "child_mohammed",
            studentName = "محمد المنصور",
            teacherId = "teacher_sci_d",
            teacherName = "أ. خالد الدوسري",
            subjectName = "العلوم",
            accentIndex = 2,
            title = "رسم مخطط الدائرة الكهربائية البسيطة",
            shortDescription = "تحديد البطارية والمفتاح والمصباح في كراسة النشاط.",
            instructions = "استخدم الألوان للتمييز بين السلك الموجب والسالب.",
            dueDateLabel = "اليوم • 7:00 م",
            createdAtLabel = "أمس",
            status = HomeworkStatus.TODAY,
        ),
        HomeworkTask(
            id = "hw_5",
            studentId = "child_sara",
            studentName = "سارة المنصور",
            teacherId = "teacher_arab_f",
            teacherName = "أ. نورة الشهري",
            subjectName = "اللغة العربية",
            accentIndex = 5,
            title = "نسخ جمل الهمزة المتوسطة",
            shortDescription = "كتابة 5 جمل بخط واضح مع التشكيل.",
            instructions = "مراعاة كتابة الحروف على السطر وقراءة الجمل بصوت مسموع.",
            dueDateLabel = "متأخر منذ أمس",
            createdAtLabel = "قبل 4 أيام",
            status = HomeworkStatus.OVERDUE,
        ),
    )

    val examResults = listOf(
        ExamResult("ex_1", "child_ahmed", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", 1, "اختبار القراءة والمفردات", "الأربعاء • 4:30 م", ExamStatus.UPCOMING, detailsNote = "يشمل الوحدة الثالثة والرابعة."),
        ExamResult("ex_2", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "اختبار الوحدة الثانية (الجبر)", "الأحد القادم • 5:00 م", ExamStatus.UPCOMING, detailsNote = "المعادلات والمتباينات."),
        ExamResult("ex_3", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "الاختبار الشهري الأول", "28 نوفمبر", ExamStatus.GRADED, 19.0, 20.0, "أداء ممتاز في خطوات الحل الجبري.", "تمت مراجعة الأخطاء الطفيفة في التبسيط."),
        ExamResult("ex_4", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "اختبار تشخيصي", "10 نوفمبر", ExamStatus.GRADED, 17.0, 20.0, "بداية جيدة وتحتاج لمزيد من التدريب في الكسور."),
        ExamResult("ex_5", "child_ahmed", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", 1, "تقييم المحادثة الأول", "25 نوفمبر", ExamStatus.GRADED, 18.0, 20.0, "نطق سليم وثقة عالية أثناء الحوار."),
        ExamResult("ex_6", "child_ahmed", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "القرآن الكريم", 4, "تسميع جزء تبارك (المرحلة 1)", "20 نوفمبر", ExamStatus.GRADED, 20.0, 20.0, "حفظ متقن وتطبيق مميز للمدود."),
        ExamResult("ex_7", "child_mohammed", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", 2, "نشاط الدوائر الكهربائية", "5 ديسمبر", ExamStatus.GRADED, 18.0, 20.0, "مشاركة فعالة في التجربة العملية."),
        ExamResult("ex_8", "child_sara", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", 5, "اختبار الإملاء الشهري", "الأحد القادم", ExamStatus.UPCOMING, detailsNote = "التركيز على اللام الشمسية والقمرية."),
    )

    val progressSeries = listOf(
        SubjectProgressSeries(
            teacherId = "teacher_math_a",
            teacherName = "أ. طارق السالم",
            subjectName = "الرياضيات",
            accentIndex = 0,
            points = listOf("أكتوبر" to 78f, "تشخيصي" to 85f, "شهري 1" to 95f),
        ),
        SubjectProgressSeries(
            teacherId = "teacher_eng_b",
            teacherName = "أ. سلمى الخطيب",
            subjectName = "اللغة الإنجليزية",
            accentIndex = 1,
            points = listOf("أكتوبر" to 82f, "تقييم 1" to 90f),
        ),
        SubjectProgressSeries(
            teacherId = "teacher_sci_d",
            teacherName = "أ. خالد الدوسري",
            subjectName = "العلوم",
            accentIndex = 2,
            points = listOf("نشاط 1" to 85f, "نشاط 2" to 90f),
        ),
    )

    val evaluations = listOf(
        TeacherEvaluation("ev_1", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", "ديسمبر 2026", "ممتاز ومنتظم", "سرعة البديهة في حل المسائل والمشاركة داخل الحصة.", "الاستمرار في مراجعة تمارين التفكير العليا.", "قبل يومين"),
        TeacherEvaluation("ev_2", "child_ahmed", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", "ديسمبر 2026", "جيد جدًا", "تفاعل واضح في المحادثة وحفظ المفردات.", "القراءة بصوت مرتفع 10 دقائق يوميًا.", "قبل 3 أيام"),
        TeacherEvaluation("ev_3", "child_ahmed", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "القرآن الكريم", "ديسمبر 2026", "متقن", "انضباط عالٍ وإجادة مخارج الحروف.", "مراجعة الورد الأسبوعي قبل الحلقة.", "أمس"),
        TeacherEvaluation("ev_4", "child_mohammed", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", "ديسمبر 2026", "متميز", "فضول علمي وتنفيذ دقيق للتجارب.", "تلخيص المفاهيم برسوم توضيحية.", "اليوم"),
        TeacherEvaluation("ev_5", "child_sara", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", "ديسمبر 2026", "يحتاج متابعة إملائية", "قراءة معبرة ومشاركة لطيفة.", "التدريب على الهمزات المتوسطة في المنزل.", "أمس"),
    )

    val reports = listOf(
        AcademicReport("rep_1", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", "الرياضيات", ReportCategory.PROGRESS, "نوفمبر - ديسمبر 2026", "8 ديسمبر 2026", "تحسن ملحوظ في مهارات الجبر وحل المعادلات الخطية مع التزام بالحضور.", listOf("الحضور" to "3 من 4 حصص", "الاختبار الشهري" to "19 / 20", "الواجبات المكتملة" to "90%"), supportsExport = false),
        AcademicReport("rep_2", "child_ahmed", "أحمد المنصور", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", ReportCategory.MONTHLY, "نوفمبر 2026", "1 ديسمبر 2026", "تطور ممتاز في مهارة الاستماع والمحادثة، ومواظبة على الأنشطة.", listOf("الحضور" to "100%", "تقييم المحادثة" to "18 / 20"), supportsExport = false),
        AcademicReport("rep_3", "child_ahmed", "أحمد المنصور", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "القرآن الكريم", ReportCategory.EVALUATION, "ديسمبر 2026", "7 ديسمبر 2026", "إتمام حفظ ومراجعة المقرر الأسبوعي بدقة عالية.", listOf("المستوى" to "متقن", "التسميع" to "20 / 20"), supportsExport = false),
        AcademicReport("rep_4", "child_mohammed", "محمد المنصور", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", ReportCategory.EXAMS, "ديسمبر 2026", "6 ديسمبر 2026", "أداء عملي متميز في وحدة الكهرباء والمغناطيسية.", listOf("نشاط المختبر" to "18 / 20"), supportsExport = false),
        AcademicReport("rep_5", "child_sara", "سارة المنصور", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", ReportCategory.HOMEWORK, "ديسمبر 2026", "7 ديسمبر 2026", "تنفيذ جيد للأنشطة مع توصية بتكثيف الإملاء المنزلي.", listOf("واجبات منجزة" to "4 من 5"), supportsExport = false),
    )

    val payments = listOf(
        PaymentRecord("pay_1", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "اشتراك شهر ديسمبر 2026", 350.0, "10 ديسمبر 2026", null, PaymentStatus.DUE, null, isBackendConfirmed = false),
        PaymentRecord("pay_2", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, "اشتراك شهر نوفمبر 2026", 350.0, "10 نوفمبر 2026", "8 نوفمبر 2026", PaymentStatus.PAID, "RCP-2026-1108", isBackendConfirmed = true),
        PaymentRecord("pay_3", "child_ahmed", "أحمد المنصور", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", 1, "اشتراك شهر ديسمبر 2026", 300.0, "12 ديسمبر 2026", null, PaymentStatus.PENDING_CONFIRMATION, null, isBackendConfirmed = false),
        PaymentRecord("pay_4", "child_ahmed", "أحمد المنصور", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "القرآن الكريم", 4, "رسوم حلقة الإتقان - ديسمبر", 200.0, "5 ديسمبر 2026", "4 ديسمبر 2026", PaymentStatus.PAID, "RCP-2026-1204", isBackendConfirmed = true),
        PaymentRecord("pay_5", "child_mohammed", "محمد المنصور", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", 2, "رسوم المختبر الشهري - ديسمبر", 250.0, "15 ديسمبر 2026", null, PaymentStatus.DUE, null, isBackendConfirmed = false),
        PaymentRecord("pay_6", "child_mohammed", "محمد المنصور", "teacher_math_e", "أ. ماجد العتيبي", "الرياضيات", 3, "اشتراك شهر نوفمبر 2026", 280.0, "10 نوفمبر 2026", "9 نوفمبر 2026", PaymentStatus.PAID, "RCP-2026-1109", isBackendConfirmed = true),
        PaymentRecord("pay_7", "child_sara", "سارة المنصور", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", 5, "اشتراك شهر ديسمبر 2026", 240.0, "3 ديسمبر 2026", null, PaymentStatus.OVERDUE, null, isBackendConfirmed = false),
    )

    val weeklySchedule = listOf(
        ScheduleSession("sch_1", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, 0, "الأحد", "5:00 م", "6:15 م", "قاعة رقم 4"),
        ScheduleSession("sch_2", "child_ahmed", "أحمد المنصور", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "القرآن الكريم", 4, 0, "الأحد", "6:30 م", "7:30 م", "حلقة الإتقان"),
        ScheduleSession("sch_3", "child_mohammed", "محمد المنصور", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", 2, 0, "الأحد", "4:00 م", "5:00 م", "مختبر العلوم 2"),
        ScheduleSession("sch_4", "child_sara", "سارة المنصور", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", 5, 0, "الأحد", "4:00 م", "5:00 م", "قاعة البراعم 1"),
        ScheduleSession("sch_5", "child_ahmed", "أحمد المنصور", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", 1, 1, "الإثنين", "4:30 م", "5:30 م", "رابط البث المباشر"),
        ScheduleSession("sch_6", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", "الرياضيات", 0, 2, "الثلاثاء", "5:00 م", "6:15 م", "قاعة رقم 4"),
        ScheduleSession("sch_7", "child_mohammed", "محمد المنصور", "teacher_math_e", "أ. ماجد العتيبي", "الرياضيات", 3, 2, "الثلاثاء", "4:00 م", "5:00 م", "قاعة رقم 2"),
        ScheduleSession("sch_8", "child_sara", "سارة المنصور", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", 5, 2, "الثلاثاء", "4:00 م", "5:00 م", "قاعة البراعم 1"),
        ScheduleSession("sch_9", "child_ahmed", "أحمد المنصور", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", 1, 3, "الأربعاء", "4:30 م", "5:30 م", "رابط البث المباشر"),
        ScheduleSession("sch_10", "child_mohammed", "محمد المنصور", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", 2, 3, "الأربعاء", "4:00 م", "5:00 م", "مختبر العلوم 2"),
        ScheduleSession("sch_11", "child_ahmed", "أحمد المنصور", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", "القرآن الكريم", 4, 4, "الخميس", "6:00 م", "7:00 م", "حلقة الإتقان"),
        ScheduleSession("sch_12", "child_mohammed", "محمد المنصور", "teacher_math_e", "أ. ماجد العتيبي", "الرياضيات", 3, 4, "الخميس", "4:00 م", "5:00 م", "قاعة رقم 2"),
    )

    val announcements = listOf(
        AnnouncementItem("ann_1", "child_ahmed", "teacher_math_a", "أ. طارق السالم", "الرياضيات", "مجموعة التفوق (أ)", AnnouncementCategory.EXAMS, "تحديد موعد اختبار وحدة الجبر", "سيُعقد اختبار الوحدة الثانية يوم الأحد القادم في تمام الساعة الخامسة مساءً، ويرجى مراجعة أوراق العمل المرفقة.", "منذ 3 ساعات", listOf("مراجعة_الجبر.pdf")),
        AnnouncementItem("ann_2", "child_ahmed", "teacher_eng_b", "أ. سلمى الخطيب", "اللغة الإنجليزية", "مجموعة المهارات (ب)", AnnouncementCategory.SCHEDULE, "تذكير بتوقيت حصة المحادثة", "تبدأ الحصة التفاعلية غدًا الساعة 4:30 مساءً بتوقيت المنصة المعتاد.", "أمس"),
        AnnouncementItem("ann_3", "child_mohammed", "teacher_sci_d", "أ. خالد الدوسري", "العلوم", "مجموعة الاستكشاف (د)", AnnouncementCategory.GENERAL, "أدوات النشاط العملي القادم", "يُرجى إحضار دفتر الرسم والمسطرة لحصة التجربة العملية القادمة.", "قبل يومين"),
        AnnouncementItem("ann_4", "child_sara", "teacher_arab_f", "أ. نورة الشهري", "اللغة العربية", "مجموعة التأسيس (و)", AnnouncementCategory.IMPORTANT, "ملاحظة هامة حول الإملاء الأسبوعي", "يرجى متابعة تدريبات الهمزة المتوسطة قبل موعد الإملاء يوم الثلاثاء.", "منذ 5 ساعات"),
    )

    val notifications = listOf(
        NotificationItem("not_1", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", NotificationType.NEW_HOMEWORK, "واجب جديد في الرياضيات", "أضاف أ. طارق السالم واجب المعادلات الخطية (ص 42).", "منذ ساعتين", isRead = false, destination = NotificationDestination.HOMEWORK),
        NotificationItem("not_2", "child_ahmed", "أحمد المنصور", "teacher_eng_b", "أ. سلمى الخطيب", NotificationType.EXAM, "موعد اختبار إنجليزي قادم", "تم جدولة اختبار القراءة والمفردات يوم الأربعاء 4:30 م.", "أمس", isRead = false, destination = NotificationDestination.EXAMS),
        NotificationItem("not_3", "child_ahmed", "أحمد المنصور", "teacher_math_a", "أ. طارق السالم", NotificationType.PAYMENT, "تذكير دفعة مستحقة", "دفعة شهر ديسمبر لمادة الرياضيات مستحقة في 10 ديسمبر.", "قبل يومين", isRead = false, destination = NotificationDestination.PAYMENTS),
        NotificationItem("not_4", "child_mohammed", "محمد المنصور", "teacher_sci_d", "أ. خالد الدوسري", NotificationType.RESULT, "صدور نتيجة نشاط العلوم", "حصل محمد على 18 من 20 في نشاط الدوائر الكهربائية.", "منذ 4 ساعات", isRead = true, destination = NotificationDestination.EXAMS),
        NotificationItem("not_5", "child_sara", "سارة المنصور", "teacher_arab_f", "أ. نورة الشهري", NotificationType.ANNOUNCEMENT, "إعلان من أ. نورة الشهري", "تنبيه بمراجعة الإملاء قبل حصة الثلاثاء.", "منذ 5 ساعات", isRead = true, destination = NotificationDestination.ANNOUNCEMENTS),
        NotificationItem("not_6", "child_ahmed", "أحمد المنصور", "teacher_quran_c", "الشيخ عبد الرحمن القاسم", NotificationType.ATTENDANCE, "تسجيل حضور", "حضر أحمد حلقة الإتقان في الموعد المحدد.", "قبل 3 أيام", isRead = true, destination = NotificationDestination.ATTENDANCE),
    )

    val messageThreads = listOf(
        MessageThread(
            id = "msg_math_a",
            studentId = "child_ahmed",
            studentName = "أحمد المنصور",
            teacherId = "teacher_math_a",
            teacherName = "أ. طارق السالم",
            subjectName = "الرياضيات",
            accentIndex = 0,
            lastMessagePreview = "مرحبًا ولي الأمر، تم إرفاق ورقة المراجعة للطالب أحمد.",
            lastTimestampLabel = "أمس • 7:20 م",
            isMessagingBackendEnabled = false,
            messages = listOf(
                ChatMessage("cm_1", senderIsParent = false, text = "السلام عليكم أستاذ وليد، مستوى أحمد في المعادلات ممتاز هذا الأسبوع.", timestampLabel = "أمس • 7:10 م"),
                ChatMessage("cm_2", senderIsParent = true, text = "وعليكم السلام، شكرًا لمتابعتكم الكريمة أستاذ طارق.", timestampLabel = "أمس • 7:15 م", deliveryStatusLabel = "سجل معاينة"),
                ChatMessage("cm_3", senderIsParent = false, text = "تم إرفاق ورقة المراجعة الإضافية في خانة الواجبات.", timestampLabel = "أمس • 7:20 م", attachmentName = "ورقة_عمل_المعادلات.pdf"),
            ),
        ),
        MessageThread(
            id = "msg_eng_b",
            studentId = "child_ahmed",
            studentName = "أحمد المنصور",
            teacherId = "teacher_eng_b",
            teacherName = "أ. سلمى الخطيب",
            subjectName = "اللغة الإنجليزية",
            accentIndex = 1,
            lastMessagePreview = "شكرًا لتعاونكم في التحضير لاختبار القراءة.",
            lastTimestampLabel = "قبل 3 أيام",
            isMessagingBackendEnabled = false,
            messages = listOf(
                ChatMessage("cm_4", senderIsParent = false, text = "شكرًا لتعاونكم في التحضير لاختبار القراءة.", timestampLabel = "قبل 3 أيام"),
            ),
        ),
        MessageThread(
            id = "msg_arab_f",
            studentId = "child_sara",
            studentName = "سارة المنصور",
            teacherId = "teacher_arab_f",
            teacherName = "أ. نورة الشهري",
            subjectName = "اللغة العربية",
            accentIndex = 5,
            lastMessagePreview = "توصية بمراجعة كلمات الهمزة المتوسطة.",
            lastTimestampLabel = "اليوم • 11:00 ص",
            isMessagingBackendEnabled = false,
            messages = listOf(
                ChatMessage("cm_5", senderIsParent = false, text = "أهلاً بكم، سارة قراءتها جميلة وتحتاج فقط مراجعة الهمزات.", timestampLabel = "اليوم • 11:00 ص"),
            ),
        ),
    )

    val pendingLinkRequests = listOf(
        PendingLinkRequest(
            id = "req_1",
            studentName = "أحمد المنصور",
            teacherName = "أ. فيصل الحربي",
            subjectName = "الحاسب الآلي",
            requestedAtLabel = "اليوم • 10:15 ص",
            statusLabel = "بانتظار موافقة المعلم",
        ),
    )

    val familyRelations = listOf(
        FamilyRelation("rel_1", "وليد المنصور", "ولي الأمر الأساسي", listOf("أحمد", "محمد", "سارة")),
        FamilyRelation("rel_2", "هند السديري", "متابع أسري (قراءة فقط)", listOf("أحمد", "محمد", "سارة")),
    )
}
