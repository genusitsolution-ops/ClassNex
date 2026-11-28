# ClassNex Android 1.0.23: real-time data refresh

**Version:** versionName 1.0.23, versionCode 23. The package `in.classnex.app` is unchanged.

**Unchanged:** the UI design, layout, colours, navigation and features. The backend API and database are also unchanged.

## The problem
Each screen loaded its data once, when it was first opened. The app keeps screens alive in the bottom tabs and the back stack. Those screens were never told that data had changed. So a student added, a fee collected or a branch renamed on one screen only appeared elsewhere after the app was restarted.

## The fix (no new architecture: the same MVVM, Retrofit and StateFlow)
1. **One app-wide "data changed" signal.** This is `data/DataSync.kt`. The existing OkHttp interceptor sees every API response. Each successful write (POST, PUT, PATCH or DELETE) increases a version number.

   Calls that change no data do not count:
   - login and logout
   - marking notifications as read
   - OCR
   - share links
   - device registration

   Incoming push notifications also count as a change.

2. **Every screen knows when its data is out of date.** `LoadVm` is in `ui/common/Common.kt`.
   - It remembers its last load and the version it loaded at.
   - When stale, it reloads the same data quietly. The current content stays on screen, with no skeleton and no full-screen reload.
   - If that quiet reload fails (for example, when offline), the current content is kept.
   - A newer load cancels an older one still in flight, so an old answer can never overwrite newer data.

3. **`syncedViewModel()`** replaces `hiltViewModel()` on every screen.
   - While a screen is visible, it reloads after any save made anywhere in the app.
   - When the user returns to a screen (back, a tab, or back from another app), it reloads only if something was saved since it loaded, or if its data is more than 30 seconds old. The 30-second rule catches changes made on the web panel or another phone.
   - Screens that already reloaded themselves after a save are not loaded twice.

4. **Screens with more than one piece of data refresh all of it:**

   | Screen | What refreshes |
   |---|---|
   | Home | the dashboard and the branch list |
   | Students | the list, the All / Active / Inactive counts and the filter lists |
   | Student profile | the profile, dues, the open attendance month, documents and the branch and batch lists |
   | Fees | the open list, the monthly summary, recent payments and the selected student's balance |
   | Collect fee | the balance; the fees the user ticked are kept |
   | Mark attendance | new batches appear. The open register reloads only if the user has not changed any mark, so unsaved work is never lost |
   | Add student and all forms | the dropdown lists (activities, batches, branches, teachers and so on); typed values are kept |

5. **Account details refresh too.** After saving academy profile, settings, branches or subscription, the account header, features and menu refresh automatically. They also refresh when the app comes back to the foreground after a minute or more.

## Files changed
- `app/src/main/java/in/classnex/app/data/DataSync.kt` (new)
- `di/NetworkModule.kt`
- `fcm/ClassNexMessagingService.kt`
- `ui/common/Common.kt`
- `ui/nav/AppNav.kt`
- `ui/academy/DashboardAndStudents.kt`
- `ui/academy/AttendanceAndFees.kt`
- `ui/academy/AttendanceFlow.kt`
- `ui/academy/AddStudent.kt`
- `ui/academy/Branches.kt`
- `ui/academy/HistoryReportsWhatsApp.kt`
- `ui/academy/MoreScreens.kt`
- `ui/admin/AdminAndCommon.kt`
- `ui/crud/Crud.kt`
- `ui/portal/PortalScreens.kt`
- `app/build.gradle.kts` (version 1.0.23 / 23)
- Tests:
  - `app/src/test/.../DataSyncTest.kt` (new)
  - `app/src/androidTest/.../UiFlowTest.kt` (new sync steps)

## Tests that were actually run (28 Nov 2026, commit e1eebcc)
- **CI "Android build" passed.** It covers:
  - compile
  - the unit tests, including the new `DataSyncTest`
  - the debug APK
  - the unsigned release APK and AAB
- **Emulator UI flow (Android 11, real test API): 48 passed, 0 failed.** Every earlier screen still works. These new create / read / update / delete checks were done without restarting the app:
  - **Create (payment):** after a fee is collected from Home, the already-open Fees tab shows "Nothing overdue". The new receipt (…00002) appears in Recent Payments, and the student card shows ₹0 overdue.
  - **Create (student):** after a student is added, the Students tab count goes up and the new student is in the list.
  - **Update (branch rename):** after "North" is renamed to "North Wing":
    - the branch screen shows the new name;
    - the Branches list shows it;
    - the Students filter offers it, and filtering by it works.
  - **Delete (holiday):** a deleted holiday disappears from the list at once.
- Screenshots: `testing/screenshots/41*–44*`. Log: `testing/ui-steps.txt`.

## Not done
- **Not tested on a physical phone:** the emulator only.
- **Release APK/AAB are unsigned:** no keystore was supplied.
- **Not deployed.**
