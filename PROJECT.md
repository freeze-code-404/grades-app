# Project: ValutaMi v2.6.0

## Architecture
Single-Activity Kotlin/Jetpack Compose Android app (`com.valutami.app`, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`, `versionCode = 6`, `versionName = "2.6.0"`), offline-first with Room (`valutami_database.db`, schema v5, idempotent migrations `1→2→3→4→5`, ZERO `.fallbackToDestructiveMigration()`), DataStore Preferences (`valutami_prefs`), Keystore AES-GCM secret storage (`valutami_secure_keystore.xml`, excluded from backup), WorkManager + `AlarmManager` notifications/reminders, `ForegroundService` Focus Timer, Glance AppWidgets, ML Kit on-device OCR, and optional Firebase Auth/Firestore sync (`BuildConfig.FIREBASE_ENABLED = false` until user provides `app/google-services.json`).

**Historical tags preserved**: `v1.5.0`, `v2.0.0`, `v2.1.0`, `v2.2.0` (`e21301e`).
**Immutable config**: NEVER modify `settings.gradle.kts` (Aliyun mirrors + `google()`). Keep `applicationId = "com.valutami.app"`. Never commit `.agents/teamwork/`.

## Code Layout
- `app/src/main/java/com/valutami/app/`
  - `MainActivity.kt`, `ValutaMiApplication.kt`
  - `data/ValutaMiRepository.kt`
  - `data/local/` (`ValutaMiDatabase.kt`, `ValutaMiDao.kt`, `ValutaMiConverters.kt`, `UserPreferencesRepository.kt`, `DemoDataSeeder.kt`, `entities/Entities.kt`)
  - `data/export/` (`CsvImportExportManager.kt`, `JsonBackupManager.kt`, `PdfReportGenerator.kt`, `TimetableExporter.kt` [P3], `TimetableOcrParser.kt` [P3])
  - `data/sync/` (`FirebaseSyncManager.kt`, `CloudSyncWorker.kt`, `GoogleDriveBackupWorker.kt` [P4])
  - `data/ai/` (`SecureKeyStore.kt` [P4], `ValutaMiAiClient.kt` [P4], `AiActionModels.kt` [P4])
  - `domain/calculator/` (`AttendanceCalculator.kt`, `GradeModifierParser.kt`, `SchoolPerformanceCalculator.kt`, `StudyAnalyticsCalculator.kt`, `UniversityPerformanceCalculator.kt`)
  - `domain/planner/` (`StudyPlanGenerator.kt`)
  - `domain/notifications/` (`PostEventPrompts.kt` [P2])
  - `system/` (`AppIconSwitcher.kt`, `BiometricLockManager.kt`, `FileShareHelper.kt`, `FocusTimerNotificationManager.kt`, `FocusTimerService.kt` [P2], `RingtonePlayer.kt` [P2], `SchoolGeofenceManager.kt`, `SmartNotificationScheduler.kt`, `ExactAlarmScheduler.kt` [P2], `ValutaMiAlarmReceiver.kt` [P2], `ValutaMiBootReceiver.kt` [P2], `SystemCalendarBridge.kt`, `ValutaMiHaptics.kt`)
  - `widget/` (`ValutaMiTodayWidget.kt`, `ValutaMiTimetableWidget.kt` [P3], `ValutaMiAgendaWidget.kt` [P3], `ValutaMiFocusWidget.kt` [P3], `WidgetConfigActivity.kt` [P3])
  - `ui/` (`ValutaMiMainScreen.kt`, `ValutaMiViewModel.kt`, `BiometricLockScreen.kt`, `onboarding/OnboardingScreen.kt`, `theme/`, `components/`, `screens/`)
- `app/src/main/res/xml/` (`backup_rules.xml`, `data_extraction_rules.xml`, `file_paths.xml`, widget info XMLs)
- `app/src/test/java/com/valutami/app/` (unit tests, migration tests, Roborazzi screenshot tests)

## Feature Inventory (All 21 Requirements Assigned)
| # | Feature | Phase | Source |
|---|---------|-------|--------|
| 1 | Push/local notifications, reminders, urgent call-style alerts & ringtones | P2 | ORIGINAL_REQUEST #1 |
| 2 | Customizable widgets (agenda, live timetable, focus/commitments) | P3 | ORIGINAL_REQUEST #2 |
| 3 | Focus Timer v2 (ForegroundService, widget, ringtones, optional sound, Pro MP3/M4A picker, Focus Shield) | P2 | ORIGINAL_REQUEST #3 |
| 4 | Improved GPS school geofence + DND (active check + restore previous filter) | P2 | ORIGINAL_REQUEST #4 |
| 5 | Activity history (`cronologia`) + double-confirm delete + biometric gate | P1 | ORIGINAL_REQUEST #5 |
| 6 | Owner verification (biometric/device credential) for sensitive actions & reset (API 26–35 safe) | P1 | ORIGINAL_REQUEST #6 |
| 7 | AI planner & assistant (read app context, confirmed actions; AI service NOT decided, see "Fase 4" notes) | P4 | ORIGINAL_REQUEST #7 |
| 8 | Enhanced deterministic non-AI study/work planner | P4 | ORIGINAL_REQUEST #8 |
| 9 | Student-friendly Guide / Help screen (10–18 yo Italian students) | P5 | ORIGINAL_REQUEST #9 |
| 10 | Interactive, skippable, re-runnable first-use tutorial | P5 | ORIGINAL_REQUEST #10 |
| 11 | Google/Cloud backup (reinstall & multi-device: Auto Backup + SAF Drive + Firebase rules) | P4 | ORIGINAL_REQUEST #11 |
| 12 | Timetable import (camera/gallery OCR + text) & export (PDF, image, Excel `.xlsx`, print) | P3 | ORIGINAL_REQUEST #12 |
| 13 | Rich post-test notifications ("Com'è andata?", "Quanto hai preso?", quick actions) | P2 | ORIGINAL_REQUEST #13 |
| 14 | Middle school track ("Scuola Media" / `CareerType.SCUOLA_MEDIA` + presets) | P1 | ORIGINAL_REQUEST #14 |
| 15 | Design switcher (`B-Ellie`, etc.) ONLY in Settings, never Home/main screens | P1 | ORIGINAL_REQUEST #15 |
| 16 | Circular grey `?` info icon beside every function/calculation/setting | P5 | ORIGINAL_REQUEST #16 |
| 17 | Automatic & customizable event/homework/task reminders | P2 | ORIGINAL_REQUEST #17 |
| 18 | Improved Agenda / Calendar / Timetable UX (fixes, week-strip, now line, clickable slots) | P3 | ORIGINAL_REQUEST #18 |
| 19 | Font & text hierarchy evaluation (`OpenDyslexic`, `displayLarge`/`Small`, no tiny `8.sp`/`10.sp`) | P5 | ORIGINAL_REQUEST #19 |
| 20 | Interactive overall UX (keypads, sliders, chips, fewer plain boxes) | P5 | ORIGINAL_REQUEST #20 |
| 21 | Release readiness, security audit, R8 build, CI update, full interactive emulator walkthrough | P6 | ORIGINAL_REQUEST #21 |

## Milestones / Phases
| Phase | Name | Requirements | Dependencies | Status | Commit |
|-------|------|-------------|--------------|--------|--------|
| P1 | Foundation, Scuola Media, Biometrics, History, Settings-Only Design & Emulator Setup | #5, #6, #14, #15 (+ dirty tree alignment + Room v5 + emulator bootstrap) | none | DONE | `b701866` |
| P2 | Smart Notifications, Urgent Call Alerts, Post-Event Check-ins, GPS/DND & Focus Timer Pro | #1, #3, #4, #13, #17 | P1 | DONE | `5776a1c` + QA fixes |
| P3 | Customizable Widgets, Agenda/Calendar/Timetable UX & Timetable Import/Export | #2, #12, #18 | P1 | DONE | see `feat(v2.6.0-p3)` |
| P4 | Deterministic Smart Planner, AI Assistant & Google/Drive Backup | #7, #8, #11 | P1 | #8 and #11 DONE; #7 on hold (AI service not chosen) | see `feat(v2.6.0-p4)` |
| P5 | Guide, Interactive Tutorial, Grey `?` Badges, Typography & Interactive UX Polish | #9, #10, #16, #19, #20 | P1–P4 | DONE | see `feat(v2.6.0-p5)` |
| P6 | Security Audit, Release Readiness, R8/CI, Real-Screen Roborazzi & Interactive Emulator QA | #21 | P1–P5 | IN PROGRESS | pending |

## Fase 4 — Note sull'assistente AI (#7)

**La scelta del servizio AI è rimandata: non decidere ora.**

### Già concordato
- L'AI propone e salva solo dopo conferma dell'utente.
- Nessuna eliminazione o reset da parte dell'AI.
- Ogni azione dell'AI va in cronologia.
- App completa anche senza AI, con piani di studio offline e gratuiti.
- Consenso e privacy da chiarire prima della pubblicazione (molti utenti minorenni).

### Opzioni aperte
- **A) Chiave API personale dell'utente**: nessun costo per lo sviluppatore, ma scomoda per i più piccoli.
- **B) Server dello sviluppatore con modello a consumo**: circa 0,20 $ al mese per studente attivo (stima, prezzi da verificare), con limiti per utente e tetto di spesa.
- **C) Ollama**: gratis sul PC dello sviluppatore per sviluppo e prove; per il pubblico serve un server, costoso se con scheda grafica.
- **Esclusa**: la chiave API dello sviluppatore dentro l'app, perché si può estrarre.

### Proposta da valutare
- Indirizzo del servizio AI configurabile, per poter passare da un'opzione all'altra.

## Interface Contracts
- **Room v5 (`ValutaMiDatabase`)**: Idempotent `MIGRATION_1_2`..`MIGRATION_4_5` (`hasColumn`, `IF NOT EXISTS`). `ValutaMiBackupPayload.schemaVersion = 5`, includes `activityHistory: List<ActivityHistoryEntity> = emptyList()`. Backward compatible with v1–v4 JSON via `ignoreUnknownKeys = true` + default values.
- **`CareerType.isSchool1To10`**: Canonical check for 1–10 grading scale (`SCUOLA` + `SCUOLA_MEDIA`). Never compare `== CareerType.SCUOLA` for scale/UI branching unless specifically distinguishing High School MIM credits (`SchoolYearTier.SCUOLA_MEDIA -> null`).
- **`BiometricLockManager.authenticateSensitiveAction(activity, title, subtitle, onSuccess, onError)`**: API 26–29 uses `BIOMETRIC_WEAK or DEVICE_CREDENTIAL` or `setDeviceCredentialAllowed(true)` (avoiding `BIOMETRIC_STRONG | DEVICE_CREDENTIAL` crash on API < 30). API 30+ uses `BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL`.
- **`SecureKeyStore` (`valutami_secure_keystore.xml`)** (only if option A of the "Fase 4" notes is chosen): Excluded in `backup_rules.xml` & `data_extraction_rules.xml`. Never write API keys to DataStore or logs.
- **Notification Deep Links**: Intent extras `valutami_nav_tab`, `valutami_open_event_id`, `valutami_open_grade_conv_event_id`, `valutami_open_focus` handled in `MainActivity` / `ValutaMiMainScreen`.
- **Per-phase Gate**: `./gradlew testDebugUnitTest lintDebug assembleDebug` pass + real Android emulator launch & PNG screenshots in `/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/e5880dde-9d65-48be-85a0-cb0c62804350` + Reviewer `APPROVE` + Auditor `CLEAN` + clean git commit (excluding `.agents/`) + Italian report to Sentinel.

## Review of the Antigravity code (done during P3)
Fixed: postponed reminders lost on app restart, invented study minutes, missing/endless "Com'è andata?", triple notifications,
Do Not Disturb outside lesson time, ringing in class, week A/B ignored outside Home, wrong hourly timetable grid, time-zone changes,
invalid typed dates saved silently, exports left in cache, Back closing the app, misleading chart axis, stock lilac containers, Times-like serif.

## Fase 4 — Piani di studio e backup (#8, #11)
- **Planner** (`domain/planner/StudyPlanGenerator.kt`, offline, no AI): takes lessons, timed events, to-dos, other plans and other tests
  into account; topics are studied, practised from the next day, reviewed 3 days later, then rehearsal and light eve.
  What does not fit is always said in `notes`, never dropped silently.
- A plan is a set of `STUDIO` agenda events (no duplicate to-dos) whose ids share a key (`StudyPlanIds`): the id of the test.
  A new plan replaces the old one; deleting the test removes the sessions still to do. "Riorganizza" keeps the order of each plan.
- **Backup, three layers**:
  1. Android Auto Backup (Google account of the phone): database and settings, no GPS position. Verified with uninstall/reinstall.
  2. `data/backup/AutoBackup.kt`: one file updated daily where the student chooses (Drive through the system picker, no account or key
     in the app), read back after writing; never written when the app is empty. The last 5 copies stay in `noBackupFilesDir`.
  3. `data/sync/` (Firestore), still off until `app/google-services.json` exists.
- **Sync** (`SyncEngine`): reads before writing, most recent edit wins, atomic `writeIfNewer`, cursor given by the server, a different
  account asks before merging, unreadable records are retried, account and cloud copy can be deleted from the app (Google Play rule).
  The rules in `firestore.rules` were tested on the Firestore emulator (18 checks).

### Turning sync on (owner)
1. Firebase project (free plan), Android app `com.valutami.app` with the SHA-1 of the release key:
   `50:59:09:DB:40:7F:49:20:8C:07:74:94:0E:B6:87:32:F6:8A:D5:F2` (read from the published APKs).
2. Authentication: enable Google. Then download `google-services.json` (after enabling, or the web client id is missing).
3. Firestore: **`(default)`** database (a named one needs billing), European location (cannot be changed), production mode.
   Publish `firestore.rules`.
4. GitHub secret `VALUTAMI_GOOGLE_SERVICES_JSON` with the content of the file. The file is git-ignored: the repository is public.

Without the file the app builds with sync off. Sign-in uses Credential Manager (`GOOGLE_WEB_CLIENT_ID` is read from the file).
`FirestoreSyncTest` (androidTest) runs the real clients against the Firebase emulators. Privacy policy and consent for minors are needed
before publishing.

## Fase 5 — Guida, tutorial e interfaccia
- `domain/help/HelpTopic.kt`: the only place for explanations; the "?" (`HelpDot`, `HelpText`) and the guide read from it.
  `HelpTopicTest` checks that the examples match the real calculators.
- `ui/onboarding/AppTour.kt`: tour on the real app; a target is any composable with `Modifier.tourTarget(...)`.
- Settings: a menu with the state of each section (`SettingsSection`); no more single long page.
- Every editor is an `EditorSheet`; numbers use `SliderRow` / `StepperRow`, grades their pickers.
- Averages: always through `SchoolPerformanceCalculator.averageOf` and `requiredNextGrade`, which follow the formula of the career.
  Rounding: `StudyAnalyticsCalculator.autoPagellaGrade` only. School credits: Allegato A, D.Lgs. 62/2017.

## Fase 6 — Sicurezza e collaudo (in corso, nessuna pubblicazione)
- With the app lock on, grades are hidden in the recent apps also before Android 13. Imported files are capped at 20 MB. Exported cells never run as formulas.
- CI: read-only by default; only the `publish` job (tags `v*`) can write, and it fails without the signing key. Phones only (`arm64-v8a`, `armeabi-v7a`); `-PallAbis` for the x86 emulator.
- Upgrade from the published 2.2.0 to 2.6.0 with the same signature: 0 differences in the 12 tables.
- `AppFlowTest` (androidTest) uses the real app like a student: onboarding, grade, to-do, study plan, timetable, university, settings, restore, study sessions.
- Two lists that looked the same: `activity_history` is a log of actions, `study_sessions` is the student's data. Clearing the first never touches the second; sessions are deleted in the Studio tab, with undo.
- A new career is saved whole (`createCareer`), so closing the app half way cannot leave it without subjects.
- Support address: valutami.assistenza@gmail.com (`SupportContact`). The owner must also select it in Firebase, Google sign-in.

- Checked on the emulator: blank card in the recent apps with the lock on, widget previews in the picker, consent before the Google sign-in.
- Reported by the owner as working on real phones: Google sign-in, sync, Drive backup. Support address selected in Firebase.
- `PhoneCalendarSync`: optional, off by default, permission asked only when turned on. One way (ValutaMi to phone), in a separate local read-only calendar; other calendars are never read or changed. The setting stays on this phone.

- Play Store: target API 36 (required for new apps since 31/8/2026), AGP 8.9.3. CI also builds an AAB, uploaded by hand. Listing, images and form answers are in `store/`.
- Android 16 emulator (`system-images;android-36;aosp_atd;x86_64`): `AppFlowTest` 10/10. It draws only after `setprop debug.hwui.drawing_enabled 1`; run `cmd package compile -m speed` first or the slow start counts as a freeze.

### Left before publishing (owner)
- Follow `store/PUBBLICARE.md`: a Play account needs an adult (18+), the audience is 13 and over (owner's choice), GitHub Pages must be on or the privacy link in the app does not open.
- `docs/PRIVACY.md` is a draft: fill in the square brackets, have an adult or expert check it, then link it from the app.
- Licence of the code. Tag `v2.6.0` only when the owner says so.

## UI rules
- Editors use `EditorSheet`; dates and times are picked, never typed. Nothing personal (grade, subject) is preselected.
- Plain Italian for ages 10-18: no "brain dump", "timebox", "slot", "geofence", "DND".
- Destructive or bulk actions offer "Annulla" through `showMessage(msg, undo)`.
- One rule for weeks A/B: `TimetableLogic.lessonsOn`.
