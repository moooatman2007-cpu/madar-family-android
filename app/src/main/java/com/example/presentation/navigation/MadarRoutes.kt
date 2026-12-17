package com.example.presentation.navigation

object MadarRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val WELCOME = "welcome"
    const val SIGN_IN = "sign_in"
    const val REGISTER_PARENT = "register_parent"
    const val STUDENT_LOGIN_INFO = "student_login_info"
    const val REGISTER_STUDENT = "register_student"
    const val RECOVER_ACCOUNT = "recover_account"
    const val VERIFY_CODE = "verify_code"

    // Parent Main Bottom Tabs
    const val HOME = "home"
    const val CHILDREN = "children"
    const val FAMILY_TEACHERS = "family_teachers"
    const val SCHEDULE = "schedule"
    const val NOTIFICATIONS = "notifications"
    const val ACCOUNT = "account"

    // Parent Detail & Feature Routes
    const val CHILD_PROFILE = "child_profile/{childId}"
    const val TEACHER_DETAILS = "teacher_details/{studentId}/{teacherId}"
    const val ATTENDANCE = "attendance/{studentId}"
    const val HOMEWORK = "homework"
    const val EXAMS = "exams/{studentId}"
    const val REPORTS = "reports/{studentId}"
    const val PAYMENTS = "payments"
    const val ANNOUNCEMENTS = "announcements"
    const val NOTIFICATION_SETTINGS = "notification_settings"
    const val MESSAGING = "messaging"
    const val MESSAGE_THREAD = "message_thread/{threadId}"
    const val LINK_CHILD = "link_child"
    const val FAMILY_RELATIONS = "family_relations"

    // Student Main Bottom Tabs (Strictly scoped to verified Student identity)
    const val STUDENT_HOME = "student_home"
    const val STUDENT_STUDY = "student_study"
    const val STUDENT_MATERIALS = "student_materials"
    const val STUDENT_WEEKLY_GOALS = "student_weekly_goals"
    const val STUDENT_FLASHCARD_PRACTICE = "student_flashcard_practice"
    const val STUDENT_TEACHERS = "student_teachers"
    const val STUDENT_SCHEDULE = "student_schedule"
    const val STUDENT_PLANNER = "student_planner"
    const val STUDENT_NOTIFICATIONS = "student_notifications"
    const val STUDENT_ACCOUNT = "student_account"

    // Student Detail & Feature Routes (Never take arbitrary studentId or expose payments)
    const val STUDENT_TEACHER_DETAILS = "student_teacher_details/{teacherId}"
    const val STUDENT_ATTENDANCE = "student_attendance"
    const val STUDENT_HOMEWORK = "student_homework"
    const val STUDENT_EXAMS = "student_exams"
    const val STUDENT_REPORTS = "student_reports"
    const val STUDENT_ANNOUNCEMENTS = "student_announcements"
    const val STUDENT_NOTIFICATION_SETTINGS = "student_notification_settings"
    const val STUDENT_JOIN_TEACHER = "student_join_teacher"
    const val STUDENT_MESSAGING = "student_messaging"
    const val STUDENT_MESSAGE_THREAD = "student_message_thread/{threadId}"

    fun childProfile(childId: String) = "child_profile/$childId"
    fun teacherDetails(studentId: String, teacherId: String) = "teacher_details/$studentId/$teacherId"
    fun attendance(studentId: String) = "attendance/$studentId"
    fun exams(studentId: String) = "exams/$studentId"
    fun reports(studentId: String) = "reports/$studentId"
    fun messageThread(threadId: String) = "message_thread/$threadId"
    fun studentTeacherDetails(teacherId: String) = "student_teacher_details/$teacherId"
    fun studentMessageThread(threadId: String) = "student_message_thread/$threadId"
}
