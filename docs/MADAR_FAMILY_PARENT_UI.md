# MADAR FAMILY — PARENT UI/UX ARCHITECTURE & DOCUMENTATION

## 1. Overview
**مدار للأسرة (Madar Family)** is a unified Android parent-experience frontend built with **Kotlin**, **Jetpack Compose**, and **Material Design 3**, featuring native **Arabic RTL** layout support and locally bundled **Cairo** & **Tajawal** fonts.

The entire UX is centered on **one unified parent account** linked to **multiple students**, where each student can be linked to **multiple independent teachers** (e.g., Math A, English B, Quran C) with zero data mixing between teachers and zero requirement to create separate parent accounts.

---

## 2. Design System (`com.example.core.designsystem` & `com.example.core.components`)
- **Theme (`MadarTheme.kt`)**: Light and Dark themes with `LocalLayoutDirection` RTL support.
- **Colors (`MadarColors.kt`)**: Deep Navy (`#0F2744`), Teal (`#0D9488`), Soft Mint (`#ECFDF5`), Warm Amber (`#FEF3C7`), Soft Coral (`#FFE4E6`), Off-white (`#F8FAFC`), Neutral Gray (`#64748B`), plus subtle per-teacher accent colors.
- **Typography (`MadarTypography.kt`)**: Bundled `Cairo` (headings/labels) and `Tajawal` (body) in `res/font/`.
- **Spacing & Shapes (`MadarSpacing.kt`)**: 8dp grid spacing tokens and rounded card/button shapes.
- **Reusable Components**:
  - `MadarButtons.kt`: `MadarPrimaryButton`, `MadarSecondaryButton`, `MadarOutlinedButton`, `MadarTextButton`
  - `MadarCards.kt`: `MadarCard`, `MadarStatCard`, `MadarStudentCard`, `MadarTeacherCard`, `MadarNotificationItem`
  - `MadarTextFields.kt`: `MadarTextField`, `MadarSearchBar`
  - `MadarBars.kt`: `MadarTopBar`, `MadarBottomBar` (with `WindowInsets.navigationBars`)
  - `MadarBadges.kt`: `MadarBadge`, `MadarAvatar`, `MadarSectionHeader`, `MadarFilterChips`, `MadarProgressIndicator`
  - `MadarStates.kt`: `MadarEmptyState`, `MadarErrorState`, `MadarLoadingState`, `MadarScreenStateView` (all 8 states: `Loading`, `Success`, `Empty`, `Error`, `NoInternet`, `NoPermission`, `DataUnavailable`, `PartialData`)
  - `MadarDialogs.kt`: `MadarInfoDialog`, `MadarConfirmDialog`
  - `MadarCharts.kt`: `MadarAttendanceDistributionBar`, `MadarSubjectProgressChart`

---

## 3. Domain Contracts & Preview Isolation
- **Contracts (`com.example.domain.repository`)**:
  - `AuthContract` & `ParentDataRepository` define clean async boundaries.
  - `UnconfiguredProductionRepository` & `UnconfiguredAuthContract` are production-safe placeholders that never return fake/mock data in production paths.
- **Preview Data (`com.example.preview`)**:
  - `MadarPreviewData` & `PreviewMadarRepository` are strictly separated and activated only in explicit Preview Mode or Compose Previews / Tests.

---

## 4. Screens Inventory & Status
| Screen | Route | Status | Notes |
|---|---|---|---|
| Splash Screen | `splash` | Implemented | Animated Madar emblem + title |
| Onboarding (3 Screens) | `onboarding` | Implemented | Generated illustrations + Skip/Next/Start |
| Welcome Screen | `welcome` | Implemented | Sign In, Create Parent Account, Student placeholder, Preview / Production mode entry |
| Auth Screens (SignIn / Register / Recover / Verify / Student Info) | `sign_in`, `register_parent`, `recover_account`, `verify_code`, `student_login_info` | Implemented (UI + Contract) | Separated from backend auth; shows clear contract status |
| Parent Home Dashboard | `home` | Implemented | Header, Horizontal Child Selector, Daily Summary, Quick Actions, Child Teachers, Factual Academic Overview, Upcoming Schedule, Activity Timeline |
| Children List | `children` | Implemented | All linked children cards + FAB to link child/teacher |
| Child Profile (9 Tabs) | `child_profile/{childId}` | Implemented | Overview, Teachers, Attendance, Homework, Exams, Progress, Reports, Payments, Announcements |
| Teacher Details | `teacher_details/{studentId}/{teacherId}` | Implemented | Strictly isolated per teacher & student |
| Attendance | `attendance/{studentId}` | Implemented | Distribution bar, teacher & month filters, chronological list, session detail dialog |
| Homework Hub | `homework` | Implemented | All/Today/Upcoming/Completed/Overdue chips, search, child & teacher filters, detail dialog |
| Exams & Results | `exams/{studentId}` | Implemented | Upcoming, graded, per-subject Canvas progress charts, teacher evaluations |
| Reports & Level | `reports/{studentId}` | Implemented | Category filters, period/teacher/student/date metadata, export status dialog |
| Payments (Parent Only) | `payments` | Implemented | Strictly grouped per child & teacher; unconfirmed payments never marked as paid |
| Weekly & Daily Schedule | `schedule` | Implemented | Weekly/Daily segmented toggle, day selector, child/teacher filters, teacher color strips |
| Announcements Center | `announcements` | Implemented | Category & child filters; only targeted announcements shown |
| Notification Center & Settings | `notifications`, `notification_settings` | Implemented | Read/unread/type/child filters, local archive, deep navigation, preference toggles |
| Messaging List & Thread | `messaging`, `message_thread/{threadId}` | Implemented (UI) | Isolated threads per teacher; honestly informs user messaging backend is not active on send |
| Link Child & Teacher | `link_child` | Implemented | Code input, QR notice, pending requests, all 6 validation states |
| Account, Settings & Family Relations | `account`, `family_relations` | Implemented | Mode switch, Dark theme, RTL toggle, UI State Inspector (8 states), Help, Privacy, Sign Out |

---

## 5. Verification
- Unit Tests (`MadarViewModelUnitTest`): Tests production-safe empty contracts, per-student teacher isolation, child switching, link code validation states, payment confirmation safety, messaging notice, and all UI state simulations.
- Robolectric Compose UI Tests (`MadarParentUiRobolectricTest` & `ExampleRobolectricTest`): Verifies RTL layout, multi-child switching, teacher detail isolation, bottom navigation across all 5 tabs, homework/exams flows, empty/error states, and tablet layout (`w840dp`).
