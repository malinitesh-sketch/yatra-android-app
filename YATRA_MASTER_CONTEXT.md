# YATRA MASTER CONTEXT

## LATEST HANDOVER

- **Current phase:** PHASE 7 + NO-OTP PHONE/PASSWORD SUPABASE AUTH (branch `main`)
- **Last completed task:** Switched registration and password login in `AuthValidators`, `SupabaseAuthRemoteDataSource`, `DefaultAuthRepository`, and `RegisterViewModel` to Supabase's built-in Email auth provider via a deterministic phone-to-email alias (`+91 9638114523` -> `919638114523` -> `u919638114523@yatra.app`), storing the real E.164 `phone_number` (`+919638114523`) and `full_name` in `user_metadata` and `UserProfile` without UI changes or SMS OTP. Verified 67 passing JVM unit tests across 14 suites, assembled `app\build\outputs\apk\debug\app-debug.apk`, installed on ADB device `72d7ef4`, and launched `com.yatra.app/.MainActivity`.
- **Current task:** Exercise live registration/login against the connected Supabase project (with Confirm Email disabled in Supabase Auth settings for instant signup sessions) and verify RLS/schema deployment.
- **Build status:** SUCCESS - `.\gradlew.bat testDebugUnitTest assembleDebug --offline --console=plain` on AGP 9.3.3 / Gradle 9.5 (`compileSdk = 36`); 67 JVM tests pass across 14 suites (0 failures, 0 errors, 0 skipped); debug APK built and installed on `72d7ef4`.
- **Important blockers:**
  - Live Supabase schema/RLS migrations (`supabase/schema.sql`) and remote auth round-trips (ensure "Confirm email" is disabled in Supabase Auth if instant session on `/auth/v1/signup` is desired) require end-to-end runtime verification against the connected project.
  - DNS access to `dl.google.com` may be unavailable in restricted shells; `--offline` / cached dependencies work cleanly.
  - SDK tooling prints a non-blocking SDK XML v4 compatibility warning.
- **Exact next action:** Verify live mobile+password signup/login on connected device `72d7ef4` and apply `supabase/schema.sql` in the Supabase SQL Editor.

## 1. Project Overview

YATRA is an Android-first, multi-tour bus tour operations application. It manages organizers, team members, drivers, travelling passengers and approved family viewers across multiple tours and buses.

The product combines tour itineraries, passenger records, family bookings, partial payments, configurable bus seat layouts, 2D/3D seat views, live bus tracking, route progress, consent-based passenger location sharing and role-scoped notifications.

## 2. Project Objectives

- Build a native Android application with Kotlin and Jetpack Compose.
- Reuse the same visual language as the provided Stitch HTML prototypes.
- Support multiple tours and multiple buses within each tour.
- Separate private passenger data from public tour information.
- Enforce role and tour permissions in both UI and backend.
- Preserve seat reservations independently from payment status.
- Provide responsive layouts, loading, empty and error states.
- Keep backend integrations secure and explicitly documented.

## 3. Confirmed Requirements

- Primary platform: Android.
- Website implementation: postponed.
- Multi-tour and multi-bus support.
- QR/invite joining requires admin approval.
- 2D seat layout is required; 3D is a required product experience with a 2D fallback.
- Family bookings group passengers and seats under one booking.
- Bus location sharing is duty-related and visible.
- Passenger location sharing is optional, consent-based, tour-limited and stoppable.
- Family viewers receive read-only, approved information only.
- Emergency alerts require read/seen/acknowledgement information.
- Supabase Auth REST and membership clients are implemented but not configured; Firebase is planned but not configured.

## 4. Technology Stack

| Area | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Architecture | MVVM + Repository Pattern |
| Build | Gradle Kotlin DSL |
| Backend | Supabase |
| Database | PostgreSQL via Supabase |
| Authentication | Supabase Auth |
| Realtime | Supabase Realtime |
| Storage | Supabase Storage |
| Push | Firebase Cloud Messaging |
| Maps | Google Maps Platform |
| Location | Android Location Services |
| Version control | Git + GitHub |

Selected and build-verified foundation versions:

| Component | Version |
|---|---|
| Android Gradle Plugin | 9.3.3 |
| Gradle wrapper | 9.5 |
| Kotlin | 2.2.10 (AGP built-in Kotlin) |
| Compose compiler plugin | 2.2.10 (matched to built-in Kotlin) |
| Compose BOM | 2026.02.01 |
| Material 3 | 1.4.0 (resolved through BOM) |
| Activity Compose | 1.9.3 |
| Lifecycle Compose | 2.9.4 |
| AndroidX Core KTX | 1.16.0 |
| Minimum / compile / target SDK | 24 / 36 / 36 |
| Build JDK | Android Studio bundled JBR 21.0.10 |
| Kotlin/Java bytecode target | 17 |

Build verification confirmed this set compiles against the installed API 36 platform and SDK Build Tools 36.0.0. Java 26 remains installed but is not used for Gradle.

## 5. Project Folder Structure

```text
yatra/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/yatra/app/
│       │   │   ├── auth/{data,domain,presentation}/
│       │   │   ├── core/{config,di}/
│   │   │   ├── familybooking/{data,domain,presentation}/
│   │   │   ├── locationtracking/{domain,presentation}/
│       │   │   ├── navigation/
│       │   │   ├── permissions/
│       │   │   ├── profile/presentation/
│       │   │   ├── roles/
│       │   │   ├── tourselection/{data,domain,presentation}/
│       │   │   ├── MainActivity.kt
│       │   │   ├── YatraRoute.kt
│       │   │   └── ui/{auth,components,screens,theme}/
│       │   └── res/
│       ├── test/java/com/yatra/app/
│       └── androidTest/java/com/yatra/app/navigation/
├── gradle/libs.versions.toml
├── gradle/wrapper/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── .gitignore
├── YATRA_MASTER_CONTEXT.md
├── YATRA_PROGRESS.md
├── supabase/{schema.sql,phase4_booking_payments.sql,phase5_seats.sql,phase7_location.sql}
├── YATRA_CHANGELOG.md
├── DEsign/
└── planing/
```

Existing `DEsign/` and `planing/` files are read-only reference assets and must not be deleted, renamed or overwritten.
The authentication, tour-selection, permission, profile and role-dashboard packages exist; remaining product feature packages are not implemented yet.

## 6. Application Architecture

- Authentication, OTP/recovery, session/membership and login UI state are exposed through ViewModels as `StateFlow`.
- Repositories abstract Supabase REST and local encrypted session storage.
- Domain models are kept separate from backend DTOs.
- NavigationGuard enforces client-side auth, membership-approval and role routing; backend policies remain the required security boundary.
- Feature modules remain isolated and share reusable Compose components.
- Loading, empty, error and retry states are required for network-backed screens.

## 7. User Roles

1. **SUPER ADMIN / ORGANIZER**
2. **TOUR TEAM MEMBER**
3. **BUS DRIVER**
4. **PASSENGER**
5. **FAMILY VIEWER**

Tour membership and permissions are separate from global role. A user may have different tour permissions in different tours.

## 8. Application Screen Inventory

- Splash, welcome, sign-in, account creation, OTP verification
- Role selection, QR/join-link flow, pending approval, approved confirmation
- Admin dashboard and tour selector
- Tour list, create/edit tour, tour details, itinerary
- Passenger list/detail/create/edit/check-in
- Family booking, individual booking, payments and receipts
- Bus list/detail/create/edit
- 2D seat layout and 3D seat experience
- Live map and passenger consent sharing
- Announcements and emergency notification details
- Team dashboard and permission management
- Driver dashboard and trip controls
- Passenger dashboard and payment summary
- Family read-only portal
- Profile, settings, privacy and help

## 9. Navigation Flow

1. Splash transitions to Welcome after a short animated entrance.
2. Welcome routes to Login.
3. Login routes to registration, OTP verification or password recovery; network authentication requires Supabase configuration.
4. Authenticated users must be approved for the selected tour.
5. Active-tour membership and role determine the authorized dashboard and permissions.
6. Invite-code joins create membership requests that remain gated by approval.
7. Organization users may switch among authorized tours.

Routes include Splash, Welcome, Login, Register, OTP Verification, password recovery, profile, tour selection/join/approval/restricted states, five role dashboards, and permission-gated family booking list/details.

## 10. Database Architecture

Planned entities:

- `users`
- `tours`
- `tour_memberships`
- `buses`
- `drivers`
- `team_members`
- `passengers`
- `families`
- `bookings`
- `booking_passengers`
- `seats`
- `seat_assignments`
- `payments`
- `routes`
- `route_stops`
- `location_updates`
- `location_sessions`
- `notifications`
- `notification_recipients`
- `invite_tokens`
- `audit_logs`

Phase 4 SQL source now creates/updates `families`, `bookings`, `booking_passengers`, `payments` and immutable `audit_logs`, with payment rollups, audit triggers and RLS. The files have not been applied to a live Supabase project; live schema/RLS validation remains pending.

Phase 7 adds `location_sessions` and `location_updates`. Bus updates are tour-member scoped; passenger updates require explicit sharing consent and are limited to the passenger, approved organizers/team members and passenger-approved family viewers. `supabase/phase7_location.sql` is mirrored in the consolidated `supabase/schema.sql`. Apply after the existing tour-membership and bus migrations, then verify RLS in a non-production Supabase project.

Phase 7 build and unit tests pass. Location display is still an explicitly labeled route preview with illustrative markers: device GPS permission/provider, foreground location collection, Supabase upload/realtime, and actual map tiles are not implemented/configured.

## 11. Authentication and Permission Model

- Supabase phone/password, OTP and recovery client flows are implemented but have not been verified against a configured project.
- QR/invite tokens are onboarding aids, not authentication.
- Invitations must expire and be revocable.
- Admin approval is mandatory before tour access.
- Team permissions must be independently scoped to tours and actions.
- Security enforcement belongs in backend policies, not only in Compose UI.
- Phase 4 payment entry is manual/offline only (`CASH`, optional `BANK_TRANSFER` or `UPI` verification tag); no online payment gateway or passenger checkout exists.
- Team payment recording requires `tour_memberships.can_record_payments = true` as well as approved, tour-scoped membership.

## 12. Design System

- Primary: `#142B4A`
- Secondary: `#2589D8`
- Accent: `#FF9F43`
- Background: `#F5F7FA`
- Cards: White
- Status colors:
  - Available: green
  - Reserved/payment pending: yellow or distinct warning
  - Occupied/paid: blue
  - Selected: orange
  - Blocked: grey
  - Emergency: red
- Typography: clean, modern and highly readable.
- Use rounded cards, consistent spacing, clear iconography and bottom navigation.

## 13. Important Business Rules

- Payment status (`PENDING`, `PARTIAL`, `PAID`) and seat allocation (`AVAILABLE`, `RESERVED`, `OCCUPIED`, `BLOCKED`) are separate.
- Booking total is `(seat_count × price_per_seat) + approved_extras - discount_amount`; remaining balance is `total_amount - paid_amount`.
- Pending or partial payment never automatically releases, cancels or changes a reserved seat.
- Only an authorized user may cancel or release a reservation.
- Every seat change and payment change must be auditable.
- A tour membership does not grant access to another tour.
- Family viewers cannot see private passenger records or payments.
- Stale GPS must not be shown as live.
- Passenger sharing may be stopped at any time and must honor the tour period.
- Passenger location remains private unless that passenger opts in and explicitly approves family viewers.
- GPS suggestions do not complete a route stop; an authorized person must confirm it.
- Push notifications are not guaranteed emergency delivery; in-app status is retained.

## 14. Development Phases

0. Workspace analysis - **COMPLETE**
1. Android project foundation - **COMPLETE**
2. UI foundation - **PARTIAL** (runtime UI verification requires an emulator/device)
3. Authentication and role management - **COMPLETE** (client implementation/build verified; live backend validation remains a deployment prerequisite)
4. Family booking and cash-only payments - **COMPLETE** (implementation and 43 unit tests/debug build verified; live Supabase validation pending)
5. Admin and tour management - pending
6. Passenger and family management - pending
7. Live bus tracking and consent-based passenger location - **IN PROGRESS** (tour-scoped UI/domain/navigation and RLS source; device GPS and live service configuration pending)
8. Map and itinerary enhancements - pending
9. Communication - pending
10. Role dashboards - pending
11. Backend integration - pending
12. Testing and release - pending

## 15. Completed, In-Progress and Pending Features

### Completed
- Phase 0 workspace/reference analysis and project documentation.
- Phase 1 Kotlin/Compose Gradle foundation and wrapper.
- Phase 2 color/type/shape/spacing tokens and reusable Material 3 components.
- Animated Splash, Welcome and Login screens, local phone/password validation, and placeholder routes.
- Phase 3 client foundations: authentication/session flows, OTP and recovery screens, membership approval routing, tour-scoped permission evaluation and five role dashboards.
- Keystore-backed encrypted session storage; session and role state are not treated as server-side authorization.
- Phase 4 family booking list/detail, manual offline payments, booking math, permission gating, SQL source, 43 passing JVM tests and debug APK build.
- Phase 7 tracking route preview, freshness rules, consent/expiry domain rules, role-aware route gating, and idempotent location SQL source are implemented; live GPS/network delivery is not configured.

### In Progress
- Phase 2 runtime navigation/screen verification on Android hardware.
- Deployment-time Supabase migration/RLS verification for Phase 3 and Phase 4.
- Phase 7 device/backend integration; Maps, Supabase and Android location services remain unconfigured.

### Pending
- Supabase configuration and live phone/OTP/recovery, migration, payment trigger, audit and RLS validation.
- Admin, tour, passenger, bus, seat, itinerary, notification and remaining role-specific screens.
- Device/backend testing and release APK generation.

## 16. Build and Test Instructions

Use Android Studio's JBR or set these variables for the current PowerShell session only:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = 'C:\Users\nites\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
```

No persistent Windows environment variables or machine-specific JDK path are stored in the project. The current build uses Gradle 9.5 with AGP 9.3.3; verification results are recorded in the latest handover and progress tracker.

Before any build:

1. Set `ANDROID_HOME` or `ANDROID_SDK_ROOT` to `C:\Users\nites\AppData\Local\Android\Sdk`.
2. Add the Android SDK platform-tools to `PATH` if needed.
3. Use the project Gradle wrapper.
4. Run a focused unit/UI test set before the full suite.

## 17. Backend and Integration Status

- Supabase: NOT CONFIGURED
- Firebase: NOT CONFIGURED
- Google Maps: NOT CONFIGURED
- Android location services: NOT CONFIGURED
- Phase 4 and Phase 5 schema/RLS sources are not applied or live-verified.
- Phase 7 `location_sessions` / `location_updates` SQL and RLS are mirrored in `supabase/phase7_location.sql` and `supabase/schema.sql`; not applied or live-verified.
- Google Maps, Android location permissions/GPS upload, and Supabase location delivery are not configured. The Phase 7 map is an explicitly labeled 2D route preview; illustrative marker positions are never presented as live coordinates.

No secrets or service-role keys belong in source code or documentation.

## 18. Known Environment Issues

- `ANDROID_HOME` and `ANDROID_SDK_ROOT` are not permanently configured; set them in the current terminal using the commands above.
- Global Gradle is not on `PATH`; use the project wrapper.
- Java 26 is the system Java, but Gradle 9.5 is run with Android Studio's bundled JBR 21.0.10.
- SDK platforms 35-37.1 and Build Tools 34.0.0-36.0.0 are installed; this project uses API 36.
- No AVD, Android system image or connected device is installed. Instrumentation tests compile but have not run.
- Shell DNS lookup for Google Maven (`dl.google.com`) failed. The verified build used cached artifacts through a temporary local Maven mirror; a clean build needs working repository access or a populated Gradle cache.
- SDK tooling warns that it understands SDK XML only through v3 while an installed SDK file uses v4; it did not prevent the build.

## 19. Reference Files

- [Stitch-style HTML prototype](/D:/yatra/DEsign/yatra.html)
- [UI design requirements](/D:/yatra/DEsign/ui%20design)
- [Full development plan](/D:/yatra/planing/full%20plan)
- [Product blueprint](/D:/yatra/planing/YATRA_Bus_Tour_Management_App_Blueprint.pdf)

## 20. Important Decisions

- Android native application first.
- Kotlin and Jetpack Compose.
- MVVM plus repository pattern.
- Supabase for future backend integration.
- Shared seat data between 2D and 3D views.
- Read-only family viewer experience.
- Backend-enforced permissions with role/tour scoping.

## 21. Phase 2 Implementation Record

### Design System

- Colors in `app/src/main/java/com/yatra/app/ui/theme/Color.kt`: navy `#142B4A`, sky blue `#2589D8`, orange `#FF9F43`, background `#F5F7FA`, white surface, plus success/warning/error/blocked tokens.
- Material 3 light color scheme in `ui/theme/Theme.kt`.
- Typography in `ui/theme/Type.kt`.
- Material shapes and spacing/corner/button/icon tokens in `ui/theme/Shape.kt`.

### Reusable Components

- `ui/components/YatraPrimaryButton.kt`: full-width 52dp button with loading/disabled handling.
- `ui/components/YatraFormFields.kt`: reusable text and password fields with errors and password visibility control.
- `ui/components/YatraComponents.kt`: bottom navigation, secondary/outlined buttons, top bar, information card, status badge, accessible avatar, loading/empty/error states and confirmation dialog.

### Implemented Screens and State

- `ui/screens/YatraSplashScreen.kt`: short fade/scale entrance, then automatic navigation.
- `ui/screens/WelcomeScreen.kt`: responsive, scrollable YATRA branding, native bus illustration, Get Started and Log in navigation.
- `ui/screens/LoginScreen.kt`: phone/password UI, keyboard-friendly scrolling/insets, forgot/create-account navigation, validation and explicit no-authentication-configured message.
- `ui/auth/LoginViewModel.kt`: login form `StateFlow`; no network authentication.
- `ui/auth/LoginFormValidator.kt`: local Indian mobile and nonblank password validation.
- `ui/screens/PlaceholderScreen.kt`: clear placeholders for registration, OTP and role dashboards.
- `navigation/YatraNavigation.kt` and `YatraRoute.kt`: route enum and basic back handling.

### Verification

- `assembleDebug`: SUCCESS.
- `testDebugUnitTest`: SUCCESS, 4 tests passed.
- `compileDebugAndroidTestKotlin`: SUCCESS; splash and Welcome-to-Login UI test source compiles.
- UI instrumentation tests were not run because no emulator/device is available.
- APK: `app/build/outputs/apk/debug/app-debug.apk`; `aapt` confirmed package `com.yatra.app`, label `YATRA`, compile/target API 36 and min API 24.

### Files Created

- Root: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`, `gradlew`, `gradlew.bat`.
- App build: `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`.
- Kotlin: `app/src/main/java/com/yatra/app/MainActivity.kt`, `YatraRoute.kt`, `navigation/YatraNavigation.kt`, `ui/auth/LoginFormValidator.kt`, `ui/auth/LoginViewModel.kt`, `ui/components/YatraComponents.kt`, `YatraFormFields.kt`, `YatraPrimaryButton.kt`, `ui/screens/LoginScreen.kt`, `PlaceholderScreen.kt`, `WelcomeScreen.kt`, `YatraSplashScreen.kt`, `ui/theme/Color.kt`, `Shape.kt`, `Theme.kt`, `Type.kt`.
- Tests: `app/src/test/java/com/yatra/app/YatraRouteTest.kt`, `app/src/test/java/com/yatra/app/ui/auth/LoginFormValidatorTest.kt`, `app/src/androidTest/java/com/yatra/app/navigation/YatraNavigationTest.kt`.

### Files Modified or Replaced

- Modified: `settings.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `MainActivity.kt`, `YatraRoute.kt`, `navigation/YatraNavigation.kt`, theme files, `YatraPrimaryButton.kt`, `WelcomeScreen.kt`.
- Replaced the initial login placeholder screen with `LoginScreen.kt`; the obsolete `LoginPlaceholderScreen.kt` was removed.

### Next Task

Run `connectedDebugAndroidTest` on an API 36 emulator/device and visually inspect Splash, Welcome and Login at compact and large sizes. Then apply the Phase 4 SQL to a non-production Supabase project and verify payment/RLS behavior.

## 22. Phase 3 Authentication and Role Foundation

### Implemented Client Files

- `auth/domain/model/AuthModels.kt`, `auth/domain/repository/AuthRepository.kt`, `auth/domain/validation/AuthValidators.kt`
- `auth/data/DefaultAuthRepository.kt`, `auth/data/SupabaseAuthClient.kt`, `auth/data/SessionStorage.kt`
- `auth/presentation/RegisterScreen.kt`, `RegisterViewModel.kt`, `OtpVerificationScreen.kt`, `OtpVerificationViewModel.kt`, `ForgotPasswordScreen.kt`, `ForgotPasswordViewModel.kt`, `SessionViewModel.kt`, `AuthScreenScaffold.kt`
- `tourselection/data/DefaultTourMembershipRepository.kt`, `TourMembershipParser.kt`, domain models/resolver/repository, and membership screens
- `navigation/NavigationGuard.kt`, `navigation/YatraNavigation.kt`
- `roles/UserRole.kt`, `permissions/Permission.kt`, `PermissionEvaluator.kt`, `profile/presentation/UserProfileScreen.kt`, and role dashboard screens

### State and Limitations

- Phone/password sign-in, signup, OTP verification/resend, password recovery/update, session refresh, profile refresh and sign-out are implemented against Supabase Auth REST endpoints.
- Membership listing and invite-code join requests are implemented against Supabase REST; client routing gates access by approved membership, selected tour and role.
- Session tokens use Android Keystore AES-GCM storage. App backup is disabled, with extraction rules also excluding session preferences from cloud backup and device transfer.
- Refresh network failures retain the encrypted refresh token and display a retryable login error; server-rejected refresh tokens are cleared.
- A selected local profile image is not uploaded; its local URI is not sent as a public `avatar_url`.
- AGP 9.3.3's built-in Kotlin support is used with Gradle 9.5; the redundant `org.jetbrains.kotlin.android` plugin was removed while retaining the Kotlin Compose compiler plugin.
- `.gitignore` excludes `local.properties`, Gradle/build outputs and IDE files. Git has not been initialized.
- No Supabase project is configured. Live auth calls, OTP type requirements, invite authorization and RLS enforcement are therefore NOT VERIFIED. Phase 4 SQL files are source-only and not applied. Client-side guards are UX only, not a security boundary.
- No emulator or device is available; visual/instrumentation verification is pending.

## 23. Phase 4 Family Booking and Cash-Only Payments

### Implemented

- `familybooking/domain/model/FamilyBooking.kt` and `domain/FamilyBookingMath.kt` define family booking, payment, seat-allocation and financial models using `BigDecimal`.
- Booking totals and remaining balances are validated separately from seat allocation; tests cover grouped family totals, partial cash amounts and reserved-seat persistence while dues remain.
- `familybooking/data/SupabaseFamilyBookingRepository.kt` fetches only the active `tour_id`, records manual payments with the authenticated `recorded_by` user ID, and reports backend errors.
- `familybooking/presentation/FamilyBookingViewModel.kt` enforces local payment capability, validates amount/date/balance, and updates list/detail state.
- `familybooking/presentation/FamilyBookingScreens.kt` provides family booking list/details, separate payment and seat badges, INR receipt summary, payment history and manual-payment dialog.
- Admins and team members with `can_record_payments = true` reach the feature through their dashboard. Team memberships retrieve the explicit capability from Supabase; client gates remain UX only.
- `supabase/schema.sql` and `supabase/phase4_booking_payments.sql` define idempotent family/booking/payment/audit schema, tour-scoped RLS, a payment rollup trigger, immutable audit log entries and a passenger-only summary view. Drivers and family viewers receive no booking/payment policy.

### Payment and Seat Rules

- Allowed recorded methods are `CASH`, `BANK_TRANSFER` and `UPI`; the latter two are offline verification tags only. No gateway or passenger checkout is implemented.
- Payments cannot exceed the booking total; server triggers recompute `paid_amount`, `remaining_balance` and `payment_status` and never alter `seat_allocation_status`.
- Passenger summary is read-only and limited to their own approved passenger booking; direct payment history is manager-only.

### Verification and Limitations

- Phase 4 `.\gradlew.bat testDebugUnitTest assembleDebug`: SUCCESS; 43 unit tests passed, zero failures/errors. Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
- An earlier Phase 4 run exposed a missing route title, a nested test annotation and stale incremental test classes after the membership model ABI change. Source issues were fixed, generated build outputs were cleaned, and the required command then passed without `--rerun-tasks` or `--no-build-cache`.
- Supabase is not configured in this workspace. The SQL has not been executed against PostgreSQL/Supabase, so live RLS, trigger, migration and REST behavior remain unverified.
- No emulator/device is available for visual family-booking UI verification.

