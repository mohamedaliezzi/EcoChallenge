# EcoChallenge 2.0 - TASK TRACKER

Legend: TODO | IN PROGRESS | BLOCKED | TESTING | DONE | NOT RUN

| ID | Task | Status | Owner group | Notes |
|----|------|--------|-------------|-------|
| T01 | Inspect environment | DONE | DevOps | Java17 OK, Maven local OK, MySQL 8.4 root OK, Git OK, gh missing, Android SDK missing initially |
| T02 | Project structure + tracking docs | DONE | All | backend/web/android/database/docs created |
| T03 | MySQL schema + seed | DONE | Backend | 16 required tables + constraints + indexes; seed loaded |
| T04 | Backend core (auth/JWT/security) | DONE | Backend | register/login/me, BCrypt, roles, JwtAuthFilter |
| T05 | Challenges/categories API | DONE | Backend | list/filter/search + CRUD admin |
| T06 | Participations + media upload | DONE | Backend | multipart, validated type/size, secure naming |
| T07 | Moderation + idempotent points | DONE | Backend | transactional approve/reject, UNIQUE reference, notifications |
| T08 | Leaderboard + teams + favorites + rewards + notifications | DONE | Backend | endpoints implemented |
| T09 | Admin dashboard + audit logs | DONE | Backend | stats + audit listing |
| T10 | Web admin app | DONE | Web | Browser-tested: login/dashboard, all routes real API data, CRUD défis/catégories, modération approval action, search/filter |
| T11 | Android app | TESTING | Android | Build VERIFIED locally (Gradle 8.7, temporary SDK, `assembleDebug` BUILD SUCCESSFUL, APK `android/app/build/outputs/apk/debug/app-debug.apk`, 7,738,385 bytes). Emulator/device execution NOT RUN |
| T12 | Backend automated tests | DONE | Backend | `CoreServicesIntegrationTest` (4 tests) PASS: login, filters, idempotent approve/points/notification, reject. `mvn test` BUILD SUCCESS (2026-12-20) |
| T13 | Integration full flow | DONE | QA | participant→submit→moderate→approve→points→leaderboard verified via API and web browser |
| T14 | API documentation | DONE | Backend | `docs/API_DOCUMENTATION.md` present |
| T15 | UML/diagrams | DONE | Architect | Mermaid diagrams present in docs |
| T16 | Final report + handoff | DONE | All | README/docs/test report/final report/handoff updated (2026-12-20) |
| T17 | GitHub repo setup | BLOCKED | DevOps | `gh` CLI absent; no git repo initialized/commit/push in workspace. Manual commands to be provided separately |
