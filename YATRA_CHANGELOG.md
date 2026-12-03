# YATRA DEVELOPMENT CHANGELOG

All meaningful development tasks and changes are recorded chronologically in this file. Previous history must never be erased.

---

## [Phase 0–2 Summary Baseline] - 2026-12-03

- **Task ID:** PHASE 0 / PHASE 1 / PHASE 2
- **Task Name:** Workspace Analysis, Android Gradle Foundation, and Compose UI Foundation
- **Files Created:** Root Gradle files (`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, wrapper), `app/build.gradle.kts`, `AndroidManifest.xml`, `MainActivity.kt`, `YatraRoute.kt`, `navigation/YatraNavigation.kt`, `ui/theme/*`, `ui/components/*`, `ui/auth/LoginFormValidator.kt`, `ui/auth/LoginViewModel.kt`, `ui/screens/*`, unit and instrumentation tests, `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`.
- **Implementation Details:** Built native Kotlin/Jetpack Compose Material 3 foundation with Stitch design tokens (`#142B4A`, `#2589D8`, `#FF9F43`, `#F5F7FA`), Splash, Welcome, Login UI with local phone/password validation, and placeholder routes.
- **Build Result:** `assembleDebug` SUCCESS; 4 unit tests passed; `compileDebugAndroidTestKotlin` SUCCESS (not run due to no device/emulator).

---

## [TASK 3.1] - 2026-12-03

- **Task ID:** TASK 3.1
- **Task Name:** Existing Project Audit
- **Files Created:** `YATRA_CHANGELOG.md`
- **Files Modified:** `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`
- **Files Deleted:** NONE
- **Implementation Details:**
  - Audited `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`, `DEsign/ui design`, `DEsign/yatra.html`, `planing/full plan`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml`, and all existing Kotlin/test sources.
  - Verified Phase 2 code matches documentation: Splash, Welcome, LoginScreen, LoginViewModel, LoginFormValidator, theme tokens, reusable components, and placeholder routes are intact.
  - Confirmed Supabase is NOT CONFIGURED (no URL, anon key, SDK dependency, or backend schema in repository).
  - Confirmed no emulator or connected Android device is available (`adb devices` empty), so Phase 2 runtime instrumentation tests remain unexecuted; no blocking compilation/unit-test issues block Phase 3.
  - Verified `YATRA_CHANGELOG.md` was missing and initialized it.
- **Bugs Encountered:**
  - `.\gradlew.bat testDebugUnitTest --offline` initially failed due to stale Gradle daemon state and missing `kotlin-compose-compiler-plugin-embeddable-2.2.10.jar` in offline cache.
- **Fixes Applied:**
  - Stopped stale daemons (`.\gradlew.bat --stop`) and ran `.\gradlew.bat testDebugUnitTest --no-daemon` online, populating the cache.
- **Build Result:** Baseline `testDebugUnitTest --no-daemon` SUCCESS (24 tasks up-to-date).
- **Test Result:** Baseline 4 JVM unit tests (`YatraRouteTest`, `LoginFormValidatorTest`) PASS.

---

## [PHASE 3] - 2026-12-03

- **Task ID:** PHASE 3 AUTH FOUNDATION
- **Task Name:** Audit and harden existing authentication/session and role-management implementation
- **Files Created:** `.gitignore`, `app/src/main/res/xml/data_extraction_rules.xml`
- **Files Modified:** `app/build.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/yatra/app/auth/data/DefaultAuthRepository.kt`, `app/src/main/java/com/yatra/app/auth/data/SupabaseAuthClient.kt`, `app/src/main/java/com/yatra/app/auth/presentation/RegisterScreen.kt`, `app/src/main/java/com/yatra/app/ui/screens/LoginScreen.kt`, `app/src/main/java/com/yatra/app/navigation/YatraNavigation.kt`, `app/src/test/java/com/yatra/app/auth/data/DefaultAuthRepositoryTest.kt`, `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`
- **Implementation Details:**
  - Existing implementation includes phone/password and OTP auth, registration, recovery, Keystore-encrypted session persistence, tour membership/invite requests, membership approval gating, permissions, profile and role dashboards.
  - Preserved encrypted refresh credentials on transient network failures, surfaced the recoverable message on Login, and continued clearing credentials when the server rejects an expired refresh token.
  - Avoided storing a device-local image URI as Supabase `avatar_url`; registration now clarifies that the selected photo has not been uploaded.
  - Disabled app backup, explicitly excluded session preferences from cloud backup/device transfer, and added ignores for local machine/build/IDE files. Git remains uninitialized.
  - Migrated to AGP 9.3.3 built-in Kotlin support by removing the redundant Kotlin Android plugin while retaining the Compose compiler plugin; Gradle 9.5 is the wrapper baseline.
  - Unit tests and APK build passed on rerun: 37 unit tests, zero failures/errors. Re-ran APK packaging and verified the final APK with `aapt` and ZIP inspection.
  - Updated project handover/progress to Phase 3 PARTIAL; Supabase configuration, backend schema/RLS and device runtime testing remain unverified.
- **Bugs Encountered:** Initial test/build attempts exposed stale Kotlin incremental outputs, an AGP 9 built-in Kotlin plugin conflict, and a malformed initial APK archive.
- **Fixes Applied:** Removed the obsolete Kotlin Android plugin per official AGP migration guidance; retried unit tests/build and re-ran the targeted APK packaging task.
- **Build Result:** SUCCESS. `.\gradlew.bat --no-daemon --offline testDebugUnitTest assembleDebug` completed successfully; `.\gradlew.bat --no-daemon :app:packageDebug --rerun-tasks` also completed successfully.
- **Test Result:** 37 JVM unit tests passed; zero failures/errors. APK verified as package `com.yatra.app`, label `YATRA`, min/compile/target SDK 24/36/36.

---

## [PHASE 4] - 2026-12-03

- **Task ID:** PHASE 4 FAMILY BOOKINGS AND OFFLINE PAYMENTS
- **Task Name:** Add family booking details, cash-only payment recording, tour-scoped database policies and financial tests.
- **Files Created:**
  - `app/src/main/java/com/yatra/app/familybooking/domain/model/FamilyBooking.kt`
  - `app/src/main/java/com/yatra/app/familybooking/domain/FamilyBookingMath.kt`
  - `app/src/main/java/com/yatra/app/familybooking/domain/repository/FamilyBookingRepository.kt`
  - `app/src/main/java/com/yatra/app/familybooking/data/SupabaseFamilyBookingRepository.kt`
  - `app/src/main/java/com/yatra/app/familybooking/presentation/FamilyBookingViewModel.kt`
  - `app/src/main/java/com/yatra/app/familybooking/presentation/FamilyBookingScreens.kt`
  - `app/src/test/java/com/yatra/app/familybooking/domain/FamilyBookingMathTest.kt`
  - `supabase/schema.sql`
  - `supabase/phase4_booking_payments.sql`
- **Files Modified:** `MainActivity.kt`, `YatraRoute.kt`, `navigation/NavigationGuard.kt`, `navigation/YatraNavigation.kt`, `core/di/AppContainer.kt`, `tourselection/domain/model/TourModels.kt`, `tourselection/data/TourMembershipParser.kt`, `tourselection/data/DefaultTourMembershipRepository.kt`, `permissions/PermissionEvaluator.kt`, admin/team dashboards, `ui/screens/PlaceholderScreen.kt`, `PermissionEvaluatorTest.kt`, `MembershipResolverTest.kt`, `NavigationGuardTest.kt`, `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`.
- **Implementation Details:**
  - Marked Phase 3 complete after the requested baseline test/build succeeded; live Supabase auth/RLS validation remains a deployment prerequisite.
  - Added tour-scoped family booking list/detail navigation for Super Admin/Organizer and team memberships with `can_record_payments = true`.
  - Implemented exact-decimal booking calculation, partial/full manual payment entry, INR summary, history, separate payment/seat badges, date/reference input and recorder ID. Offline `BANK_TRANSFER`/`UPI` tags are supported; no online checkout or gateway is present.
  - Added SQL booking/payment rollup, payment audit and immutable audit log triggers, passenger own-booking summary access, and default-deny policies for drivers/family viewers.
  - Seat allocation remains independent from payment status; no dues-based seat release or cancellation is implemented.
- **Bugs Encountered:** First compile caught new routes missing from an exhaustive placeholder title mapping. The subsequent build packaged the APK but exposed a nested `@Test` annotation and stale incremental test classes following the membership model ABI change.
- **Fixes Applied:** Added route titles, moved the navigation test into class scope, and cleared generated build outputs to resolve stale incremental test classes. No Gradle versions/plugins were changed; no `--rerun-tasks` or `--no-build-cache` flags were used.
- **Build Result:** SUCCESS - after the generated-output clean, `.\gradlew.bat testDebugUnitTest assembleDebug` completed successfully. Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
- **Test Result:** 43 JVM unit tests passed; zero failures/errors. Added tests for booking totals, partial cash payments, reserved-seat persistence, permission flag enforcement, route access and capability parsing.
- **Remaining Verification:** Supabase SQL has not been applied to a live project, and runtime UI/instrumentation checks still require an emulator/device.

---

## [PHASE 5] - 2026-12-03

- **Task ID:** PHASE 5 2D BUS SEAT PLANNER & REASSIGNMENT AUDIT
- **Task Name:** 2D Bus Seat Planner, Atomic Reassignment/Swap, Audit Trail, and Supabase SQL/RLS (`phase-5-seats-2d`)
- **Files Created:** `app/src/main/java/com/yatra/app/seatplanner/domain/model/SeatModels.kt`, `app/src/main/java/com/yatra/app/seatplanner/domain/SeatPlannerEngine.kt`, `app/src/main/java/com/yatra/app/seatplanner/domain/repository/SeatPlannerRepository.kt`, `app/src/main/java/com/yatra/app/seatplanner/data/SupabaseSeatPlannerRepository.kt`, `app/src/main/java/com/yatra/app/seatplanner/presentation/SeatPlannerViewModel.kt`, `app/src/main/java/com/yatra/app/seatplanner/presentation/SeatPlannerScreen.kt`, `app/src/test/java/com/yatra/app/seatplanner/domain/SeatPlannerEngineTest.kt`, `supabase/phase5_seats.sql`
- **Files Modified:** `app/src/main/java/com/yatra/app/YatraRoute.kt`, `app/src/main/java/com/yatra/app/MainActivity.kt`, `app/src/main/java/com/yatra/app/core/di/AppContainer.kt`, `app/src/main/java/com/yatra/app/navigation/NavigationGuard.kt`, `app/src/main/java/com/yatra/app/navigation/YatraNavigation.kt`, `app/src/main/java/com/yatra/app/permissions/PermissionEvaluator.kt`, `app/src/main/java/com/yatra/app/tourselection/domain/model/TourModels.kt`, `app/src/main/java/com/yatra/app/tourselection/data/TourMembershipParser.kt`, `app/src/main/java/com/yatra/app/tourselection/data/DefaultTourMembershipRepository.kt`, `app/src/main/java/com/yatra/app/ui/screens/PlaceholderScreen.kt`, `app/src/main/java/com/yatra/app/ui/screens/dashboards/AdminDashboardScreen.kt`, `app/src/main/java/com/yatra/app/ui/screens/dashboards/TeamDashboardScreen.kt`, `app/src/test/java/com/yatra/app/navigation/NavigationGuardTest.kt`, `app/src/test/java/com/yatra/app/permissions/PermissionEvaluatorTest.kt`, `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`, `YATRA_CHANGELOG.md`
- **Files Deleted:** NONE
- **Implementation Details:**
  - Implemented configurable `2+3` and `2+2` 2D top-down bus floorplan (`SeatPlannerEngine`, `SeatPlannerScreen`) with driver cabin, entrance door, aisle, seat numbers, passenger initials, and 5 distinct visual states (`AVAILABLE`, `RESERVED`, `OCCUPIED`, `BLOCKED`, `SELECTED`).
  - Added passenger/family search highlighting, tap-to-inspect bottom sheet (gating passenger & payment details behind authorized roles), single seat assignment, bulk family seat assignment, atomic seat reassignment/swap without double-booking, block/unblock controls, and audit log viewer.
  - Enforced `can_manage_seats` flag on `TourMembership` and `PermissionEvaluator.canManageSeats` / `NavigationGuard`.
  - Created idempotent `supabase/phase5_seats.sql` with `buses`, `seats`, `seat_assignments`, unique double-booking constraints, `assign_or_reassign_seat`, `bulk_assign_family_seats`, `set_seat_blocked` RPCs, `audit_logs` triggers, and `tour_id`-scoped RLS (`DROP POLICY IF EXISTS` before `CREATE POLICY`).
- **Build Result:** SUCCESS (`.\gradlew.bat testDebugUnitTest assembleDebug` on Gradle 9.5 / AGP 9.3.3; `app/build/outputs/apk/debug/app-debug.apk` built).
- **Test Result:** 50 JVM unit tests passed across 11 test suites (0 failures, 0 errors, 0 skipped), including 6 new `SeatPlannerEngineTest` cases plus new `PermissionEvaluatorTest` and `NavigationGuardTest` cases.

---

## [PHASE 6] - 2026-12-03

- **Task ID:** PHASE 6 INTERACTIVE 3D BUS INTERIOR VIEW
- **Task Name:** 2D/3D Segmented Toggle, Interactive 3D Cabin Visualization, Low-Memory Fallback, and Sync Tests (`phase-6-seats-3d`)
- **Files Created:**
  - `app/src/main/java/com/yatra/app/seatplanner/presentation/BusInterior3DView.kt`
  - `app/src/test/java/com/yatra/app/seatplanner/presentation/SeatPlanner3DStateTest.kt`
- **Files Modified:**
  - `app/src/main/java/com/yatra/app/seatplanner/domain/model/SeatModels.kt`
  - `app/src/main/java/com/yatra/app/seatplanner/presentation/SeatPlannerViewModel.kt`
  - `app/src/main/java/com/yatra/app/seatplanner/presentation/SeatPlannerScreen.kt`
  - `app/src/main/java/com/yatra/app/navigation/YatraNavigation.kt`
  - `app/src/main/java/com/yatra/app/ui/screens/dashboards/AdminDashboardScreen.kt`
  - `app/src/main/java/com/yatra/app/ui/screens/dashboards/TeamDashboardScreen.kt`
  - `YATRA_MASTER_CONTEXT.md`
  - `YATRA_PROGRESS.md`
  - `YATRA_CHANGELOG.md`
- **Files Deleted:** NONE
- **Implementation Details:**
  - Added `SeatViewMode` (`TWO_D`, `THREE_D`) and `CabinCameraState` (clamped pitch, yaw, and zoom with reset) to `SeatModels.kt` and `SeatPlannerViewModel.kt`.
  - Added top `2D View | 3D View` segmented toggle in `SeatPlannerScreen.kt`, preserving active bus, passenger search highlights, reassign/bulk modes, and selected seat across switches.
  - Built native Compose `BusInterior3DView` with `graphicsLayer` 3D perspective stage, front windshield + driver cockpit, center aisle, raised 3D seats (`Seat3DChair`) with initials/avatars and the 5 shared status states (`AVAILABLE`, `RESERVED`, `OCCUPIED`, `BLOCKED`, `SELECTED`), touch pinch/rotate + button controls, and automatic low-memory fallback (`isDeviceLowMemory` / `triggerLowMemoryFallback`) back to 2D View with a user-visible fallback banner.
  - Tapping any 3D seat opens the shared `SeatInspectorSheetContent` bottom sheet.
- **Build Result:** SUCCESS (`.\gradlew.bat testDebugUnitTest assembleDebug` on Gradle 9.5 / AGP 9.3.3, `compileSdk = 36`; `app/build/outputs/apk/debug/app-debug.apk` built).
- **Test Result:** 54 JVM unit tests passed across 12 test suites (0 failures, 0 errors, 0 skipped), including 3 new `SeatPlanner3DStateTest` cases for 2D/3D selection sync, camera bounds/reset, and low-memory 2D fallback.

---

## [PHASE 7] - 2026-12-03

- **Task ID:** PHASE 7 LIVE BUS TRACKING & OPT-IN PASSENGER LOCATION
- **Task Name:** Add multi-bus 2D route tracking preview, freshness/consent domain rules, role-aware navigation and tour-scoped location RLS.
- **Files Created:** `app/src/main/java/com/yatra/app/locationtracking/domain/LocationTrackingRules.kt`, `app/src/main/java/com/yatra/app/locationtracking/presentation/LiveTrackingViewModel.kt`, `LiveTrackingScreen.kt`, `PassengerLocationSharingScreen.kt`, `app/src/test/java/com/yatra/app/locationtracking/domain/LocationTrackingRulesTest.kt`, `supabase/phase7_location.sql`.
- **Files Modified:** `YatraRoute.kt`, `navigation/NavigationGuard.kt`, `navigation/YatraNavigation.kt`, role dashboard screens, `ui/screens/PlaceholderScreen.kt`, `YatraRouteTest.kt`, `NavigationGuardTest.kt`, `supabase/schema.sql`, `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`.
- **Implementation Details:**
  - Added distinct bus marker colors, route/stop preview, bus switcher, selected-bus details, freshness labels, and 2D fallback when Maps/3D configuration is unavailable. Marker positions are explicitly illustrative; unknown or stale GPS is never labeled live.
  - Added passenger opt-in/stop controls, tour-window gating and auto-expiry rules, plus pure role/tour/privacy filtering for bus and passenger locations.
  - Added protected LiveTracking and PassengerLocationSharing routes. Family members can open bus tracking; passenger location visibility requires active sharing plus explicit family approval or authorized organizer/team access.
  - Added idempotent `location_sessions` / `location_updates` SQL and RLS policies in the migration and consolidated schema.
- **Integration Limitations:** Supabase credentials, Android GPS permission/provider, Google Maps key/SDK, and live location upload/realtime service are not configured. UI/domain consent state is local and is not a substitute for server persistence or an active GPS foreground service. Live backend/RLS behavior remains unverified.
- **Build Result:** SUCCESS - `.\gradlew.bat testDebugUnitTest assembleDebug` completed on Gradle 9.5 / AGP 9.3.3 / compileSdk 36.
- **Test Result:** 58 JVM tests across 12 suites passed, zero failures/errors. Added focused freshness labels, consent/expiry, tour-scoped access, role-filtering and navigation cases.

### Phase 7 SQL Policy Correction

- Corrected `location_sessions_update_owner` `WITH CHECK` to pass `bus_number` to `yatra_can_manage_location_session`, matching its signature and the `USING`/insert policies in both SQL files.
- Confirmed `supabase/schema.sql` Phase 7 section matches `supabase/phase7_location.sql` exactly after trimming the section boundary, with no trailing whitespace.
- **Verification:** `.\gradlew.bat testDebugUnitTest assembleDebug` SUCCESS; all 58 JVM tests passed. Gradle 9.5, AGP 9.3.3 and `compileSdk = 36` remain unchanged.


---

## [SUPABASE CONNECTION SETUP] - 2026-12-03

- **Task ID:** PHASE-SUPABASE-CONNECT
- **Task Name:** Configure Local Supabase Client Credentials, Secret Protections, and Phase 7 SQL Sync (`phase-supabase-connect`)
- **Files Created:**
  - `local.properties.example`
  - `supabase/README.md`
  - `app/src/test/java/com/yatra/app/core/config/SupabaseConfigTest.kt`
- **Files Modified:**
  - `app/build.gradle.kts` (`SUPABASE_ANON_KEY` fallback to `SUPABASE_PUBLISHABLE_KEY` via `local.properties` / env vars; Gradle 9.5, AGP 9.3.3, `compileSdk = 36` unchanged)
  - `app/src/main/java/com/yatra/app/core/config/SupabaseConfig.kt` (rejects `sb_secret_` and `service_role` keys client-side)
  - `.gitignore` (protects `local.properties`, `.env`, `.env.*`, `*.env`)
  - `supabase/phase7_location.sql`, `supabase/schema.sql` (merged `origin/fix-phase7-sql-bus-number` so `location_sessions_update_owner` checks `bus_number`)
  - `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`, `YATRA_CHANGELOG.md`
- **Local-Only Changes (Not Tracked in Git):** Updated gitignored `local.properties` with `SUPABASE_URL` and publishable `SUPABASE_ANON_KEY` (no `service_role`, `sb_secret_`, or database password stored).
- **Build Result:** SUCCESS (`.\gradlew.bat testDebugUnitTest assembleDebug` on Gradle 9.5 / AGP 9.3.3 / `compileSdk = 36`).
- **Test Result:** 64 JVM unit tests passed across 14 suites (0 failures, 0 errors, 0 skipped), including 3 new `SupabaseConfigTest` cases.

---

## [NO-OTP PHONE+PASSWORD AUTH] - 2026-12-03

- **Task ID:** AUTH-PHONE-EMAIL-ALIAS
- **Task Name:** Switch Mobile Registration & Password Login to No-OTP Supabase Email Alias Mapping (`main`)
- **Files Modified:**
  - `app/src/main/java/com/yatra/app/auth/domain/validation/AuthValidators.kt`
  - `app/src/main/java/com/yatra/app/auth/data/SupabaseAuthClient.kt`
  - `app/src/main/java/com/yatra/app/auth/data/DefaultAuthRepository.kt`
  - `app/src/main/java/com/yatra/app/auth/presentation/RegisterViewModel.kt`
  - `app/src/test/java/com/yatra/app/auth/domain/validation/AuthValidatorsTest.kt`
  - `app/src/test/java/com/yatra/app/auth/data/DefaultAuthRepositoryTest.kt`
  - `YATRA_MASTER_CONTEXT.md`, `YATRA_PROGRESS.md`, `YATRA_CHANGELOG.md`
- **Implementation Details:**
  - Added deterministic phone-to-email alias helpers (`toCanonicalPhoneDigits`, `toSupabaseAuthEmail`, `extractPhoneFromAliasEmail`) mapping formats like `+91 9638114523` / `9638114523` -> `919638114523` -> `u919638114523@yatra.app`.
  - Updated `SupabaseAuthRemoteDataSource.signInWithPassword` and `signUp` to send the alias `email` + `password` to Supabase's built-in Email auth endpoints (`/auth/v1/token?grant_type=password` and `/auth/v1/signup`), storing `full_name`, `phone_number`, and `phone` (`+919638114523`) in `user_metadata` while keeping Login/Register UI screens unchanged.
  - Updated `signUp`, `parseUserProfile`, `DefaultAuthRepository.register`, and `RegisterViewModel` so immediate authenticated signup sessions transition directly into `AuthState.Authenticated` without SMS OTP (while surfacing an actionable message if Confirm Email is still enabled on Supabase).
  - Updated existing auth unit tests and added tests for phone normalization/alias email mapping, direct registration authentication, and normalized password login.
- **Build Result:** SUCCESS (`.\gradlew.bat testDebugUnitTest assembleDebug --offline --console=plain` on Gradle 9.5 / AGP 9.3.3 / `compileSdk = 36`).
- **Test Result:** 67 JVM unit tests passed across 14 suites (0 failures, 0 errors, 0 skipped).
- **Device Deployment:** Installed `app/build/outputs/apk/debug/app-debug.apk` on ADB device `72d7ef4` (`adb -s 72d7ef4 install -r`) and launched `com.yatra.app/.MainActivity`.
