# EcoChallenge 2.0 - Progress

## Status legend
- TODO / IN PROGRESS / BLOCKED / TESTING / DONE / NOT RUN

## Environment (discovered)
- OS: Windows (win32)
- Java: 17.0.12 (JAVA_HOME=C:\Program Files\Java\jdk-17) - OK
- Maven: local Maven available/used (previously downloaded to %LOCALAPPDATA%\Temp\opencode\apache-maven-3.9.9) - OK
- MySQL: MySQL Server 8.4 running as service MySQL84; mysql.exe at C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe; local root access verified - OK
- Git: 2.52.0.windows.1 - OK (but no repository initialized in workspace)
- GitHub CLI (gh): NOT INSTALLED - BLOCKED for auto repo creation/publish
- Android Studio: installed (C:\Program Files\Android\Android Studio); Android SDK/platform-tools not permanently configured in project, but temporary SDK used for build - PARTIAL
- Gradle: 8.7 - OK
- curl/Python: available

## Decisions
- Use Maven build (`mvn` / `mvnw.cmd` where usable).
- DB name: `ecochallenge`. Use env-configurable datasource (default localhost:3306, user root). Real password not committed; `.env.example` provided.
- JWT-based stateless auth (jjwt).
- File uploads stored on local filesystem under configurable `app.upload.dir` (default `uploads/`), served via static resource handler.
- No JPA/Hibernate; all data access via JdbcTemplate.

## Phase log
- [DONE] Phase A: foundations (structure, DB, backend, auth)
- [DONE] Phase B: integration verification (API curl + web browser smoke)
- [DONE] Phase C: final verification pass (2026-12-20)
  - Backend automated tests added and passing: `CoreServicesIntegrationTest` (`mvn test`, profile `test`, DB `ecochallenge_test`) → `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
  - Tests cover login JWT/moderator role, challenge filters, transactional/idempotent approval (MockMultipartFile submit, approve once, points awarded once, repeat approve throws BadRequestException, notification created), rejection notification/no points.
  - Removed obsolete placeholder tests `IntegrationFlowTest.java` and `PwTest.java`.
  - Web admin browser tests expanded (http://localhost:5500, backend localhost:8080): all routes rendered real API data (dashboard 8 cards, challenges 5, participations 7, categories 5, users 5, rewards 3, audit 6).
  - Moderation browser action verified: `webtest@ecochallenge.local` registered via API, participation #8 submitted with PNG proof, admin approved in UI with comment; row #8 became APPROVED, pending 2→1, DB showed exactly one `PARTICIPATION:8:APPROVE` point row (amount 50, user total 50).
  - Challenge CRUD browser-verified: created "Défi test web" (#6), edited to "Défi test web modifié", deleted via confirmation; table returned to 5.
  - Category CRUD browser-verified: created "Test Web" (#6), deleted via confirmation; table returned to 5.
  - Challenge search/filter verified: "velo" returned 1 row; clearing restored 5.
  - Favicon inline SVG added to `web/index.html` to remove 404 console noise.
  - Android build verified locally: temporary SDK downloaded to `%LOCALAPPDATA%\Temp\opencode\android-sdk` (not committed; `android/local.properties` remains gitignored), packages `platforms;android-34`, `build-tools;34.0.0`, `platform-tools` installed.
  - `gradle -p android assembleDebug` (Gradle 8.7) → **BUILD SUCCESSFUL**; APK: `android/app/build/outputs/apk/debug/app-debug.apk` (7,738,385 bytes, 2026-12-20).
  - Build fixes applied (source): corrupted accented characters in Android XML/Kotlin, invalid `android:layoutGravity`, missing adaptive-icon fallback for minSdk 24, missing `ChallengeAdapter` import.

## Remaining limitations
- Android emulator/device execution **NOT RUN** (APK built, runtime not validated on device/emulator).
- No CI pipeline.
- No Git repository initialized/committed/pushed in workspace; GitHub CLI (`gh`) not installed.
- No password reset/email verification; no generalized pagination.
