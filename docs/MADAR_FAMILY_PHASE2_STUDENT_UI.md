# MADAR FAMILY — Phase 2: Student Experience & Role-Based Integration

## Architectural Separation (Parent vs. Student)
1. **Verified Role & Identity Contract (`MadarModels.kt`, `MadarContracts.kt`, `ParentSessionViewModel.kt`)**:
   - `AccountRole` (`PARENT`, `STUDENT`) and `VerifiedAccountSession` bind the authenticated user's role and (for students) non-null `boundStudentId`.
   - `AuthContract.signInStudent(...)` returns `ScreenUiState<VerifiedAccountSession>`, so user permissions and UI graph routing come strictly from verified account identity—never from an interactive UI role-switcher or privilege toggle.
   - Signing out (`signOutToWelcome`) clears `verifiedSession` and resets `StudentDataViewModel`.

2. **Strict Data & Scope Isolation (`StudentDataRepository`, `PreviewStudentRepository`)**:
   - Student sessions load data strictly for `boundStudentId` (e.g., `child_ahmed` sees only Ahmed's 3 linked teachers, attendance, homework, exams, schedule, announcements, and notifications).
   - Sibling data (`child_mohammed`, `child_sara`) and Parent-only records (`PaymentRecord`, `FamilyRelation`, `ChildStudent` lists, `NotificationType.PAYMENT`, and `NotificationDestination.PAYMENTS`) are completely excluded at both repository and UI/navigation levels.
   - `UnconfiguredStudentProductionRepository` keeps production paths clean with zero mock data.

3. **Student Screens (`presentation/screens/student/`) & Navigation (`MadarRoutes.kt`, `MadarAppRoot.kt`)**:
   - Dedicated Student tabs (`StudentBottomTab`): `الرئيسية`, `مدرسوني`, `الجدول`, `الإشعارات`, `حسابي` (plus adaptive `NavigationRail` on screens `>= 600.dp`).
   - Role-guarded routes in `MadarAppRoot.kt` prevent Student accounts from accessing Parent routes (`CHILDREN`, `PAYMENTS`, `FAMILY_RELATIONS`, `LINK_CHILD`) and vice versa.
   - Dedicated screens: `StudentSignInScreen`, `StudentHomeScreen`, `StudentTeachersScreen`, `StudentTeacherDetailsScreen`, `StudentAttendanceScreen`, `StudentHomeworkScreen`, `StudentExamsScreen`, `StudentScheduleScreen`, `StudentAnnouncementsScreen`, `StudentNotificationsScreen`, `StudentNotificationSettingsScreen`, `StudentMessagingListScreen`, `StudentMessageThreadScreen`, `StudentJoinTeacherScreen`, and `StudentAccountSettingsScreen`.
