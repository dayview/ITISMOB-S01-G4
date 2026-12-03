# HANDOFF: Purrfolio Phase 1 (functions 2.1 to 2.4)

> **Update 2026-11-13: Java port.** Master migrated the whole app from Kotlin to Java (PR #4) and removed the Kotlin plugin, so the Phase 1 files were ported to Java on branch `leon/phase1-java-port`. File names below now end in `.java`, and `PetModels.kt` became four classes: `Pet.java`, `PetDraft.java`, `PetMigrations.java` and `DemoPets.java`. Behaviour is unchanged. Names that differ from the Kotlin version: `PetPhotoStore.importPhoto()` (was `import()`, a reserved word in Java), `PetDraft.isDirty()` is a method, `PetScreenHost.setBackHandler(Runnable)`, and `PetRules.isDuplicateName` takes a `List<Pet>`. Code snippets and the Kotlin-era verification notes are kept as history; the current QA results are in `docs/visual-qa/RESULTS.md`.

Read this first, then `CLAUDE.md`, then `docs/PHASE1_GUIDE.md`. Written 2026-10-31 at the end of a planning and code-drafting session in Claude.ai. Nothing from that chat carries over except what is in these files.

## 1. How to work with Leon

- **Leon is writing the code himself to learn.** Default to explaining, reviewing, and answering questions. Do not edit or create files unless he asks. Show proposed changes as snippets first.
- Keep the default permission mode so every edit needs approval.
- If something here conflicts with the wireframes or the MCO1 proposal, stop and ask Leon.

## 2. Project in one paragraph

Purrfolio (repo `dayview/ITISMOB-S01-G4`) is an Android pet-care organizer for the ITISMOB course (MCO1 proposal: "Purrfolio: Your Pet's Life in Pawgress"). Java (ported from Kotlin, see the note above), **Views built programmatically** (no Compose), minSdk 24, compileSdk/targetSdk 35, only `core` and `appcompat` as dependencies. Pets, logs and reminders are `JSONObject` lists in SharedPreferences (`purrfolio_demo`), owned by `MainActivity`. Navigation is `MainActivity.render("Screen Name")` with a string back stack.

**Scope: frontend only.** No Firebase, network calls, auth, new permissions, or fake "it works" claims. Unfinished features are labelled previews.

## 3. Leon's functions and order

2.1 Add Pet, 2.2 View Pet Profile, 2.3 Edit Pet Profile, 2.4 Manage Multiple Pets, 3.1 Care Circle, 5.1 Pet Paperless Inbox, 5.6 Unified Pet Timeline, 5.7 Pet Passport.

Order of work: **Phase 1 = 2.1 to 2.4**, then 5.7, then 5.6, then 5.1, then 3.1. Other teammates' functions are off limits.

## 4. Decisions already made (do not reopen without asking)

| Decision | Detail |
|---|---|
| Code layout | Same flat folder and package as master: `app/src/main/java/com/purrfolio/mco1/`. No sub-packages. |
| Add Pet | Real 4-step flow: Photo + name, Species/breed/sex, Optional details, Review. Only the name is required. |
| Demo pets | Luna and Simba stay for development, shown only in debuggable builds; saved only if the tester taps "Add to my pets". |
| View Pet Profile (2.2) | New `PetProfileScreen`, reached from the ⋯ menu on Pet Detail ("Pet profile" is the first item). |
| Photos | `PickVisualMedia` picker, copied into `filesDir/pets/` as a JPEG, stored as a `file://` URI string. |
| Data seam | `Pet` class converts to and from the existing JSON. Screens use the `PetScreenHost` interface and never touch `MainActivity` directly. |
| Draft state | `PetDraft` lives in `MainActivity` and is saved in the instance-state Bundle, so typing survives the photo picker and rotation. |
| Forms | Single column, labels above, errors replace helper text, optional fields marked "(optional)". Chips for Species and Sex. |
| Accessibility bar | 48dp touch targets, 4.5:1 text contrast, 3:1 for input borders (`fieldBorder`), TalkBack roles and labels, visible focus rings. |
| Dependencies | None added. 5.1 uses the plain `OpenDocument` file picker (decided); the ML Kit Document Scanner is not used. |
| Strings | The repo has no `strings.xml`. Text stays in the screen files for now. |

## 5. What exists

Delivered as `purrfolio-phase1.zip` (unzips at the repo root):

- 13 new files in `app/src/main/java/com/purrfolio/mco1/`: `PetRules.java`, `Pet.java`, `PetDraft.java`, `PetMigrations.java`, `DemoPets.java`, `PetPhotoStore.java`, `PetUi.java`, `PetScreenHost.java`, `PetForm.java`, `AddPetFlow.java`, `EditPetScreen.java`, `MyPetsScreen.java`, `PetProfileScreen.java`.
- (Kotlin-era `phase1-shared-files.patch`, no longer applies; the edits are now committed on the branch) small edits to `MainActivity.java` (about 150 added lines, wiring only), `ReferenceScreens.java` (`petOptions()` adds "Pet profile"), and `AndroidManifest.xml` (photo-picker back-port service entry).
- `docs/visual-qa/capture_pets.py`, `docs/PHASE1_GUIDE.md`, `CLAUDE.md`.

Leon has been (or is about to be) adding these by hand on his own branch (suggested name `leon/phase1-pets`, created from an up-to-date `master`). **Check the actual state with `git status` and the audit prompt in section 8; do not assume it is applied.**

## 6. How well verified (be honest about this)

**Checked:**
- Kotlin version: all 10 files compiled against the Android SDK (API 34 stubs) with Kotlin 2.0.21. Java port: builds with `./gradlew :app:assembleDebug` and passed the emulator QA in `docs/visual-qa/RESULTS.md`.
- The new `MainActivity` block compiles in a test harness with stubbed members.
- The patch applies cleanly to a fresh clone of master.
- `PetRules` passes 29 unit-style checks (ages, validation, dates, duplicates).

**Not checked:**
- No full Gradle/AGP build, no lint run, no emulator or device run, no TalkBack pass.
- The small edits inside `render()`, `onCreate`, `onSaveInstanceState`, `navigateBack()` and `restore()` were reviewed by eye only.
- The real `androidx.activity` `PickVisualMedia` API was used from memory of its signature (`PickVisualMediaRequest(PickVisualMedia.ImageOnly)`), not compiled against the real library.

Expect the first real build to surface small errors. Fix them as they appear.

## 7. Known risks and things to watch

1. **Photo picker** falls back to the system picker on devices without Google Play services (Android 11 to 12). Test on an emulator image without Play Store too.
2. **Back stack:** after *adding* a pet, `commitPet` calls `render("Pet Detail", recordHistory = false)` so Back does not reopen the form; after *editing* it calls `navigateBack()`. Verify both from a cold start and after rotation.
3. **Draft cleanup:** `render()` discards the draft (and a newly copied photo) when leaving a form screen. Check no orphan files remain in `filesDir/pets/`.
4. **Old code is now bypassed, not deleted:** `petForm()`, `myPets()`, `petCard()` in `PhaseTwoScreens.java` are unused. Remove them in a separate PR after Leon's PR merges.
5. **Wireframe difference:** the forms are single-column with labels above. Weight and Sex are no longer side by side as in the wireframe. The team may want to decide.
6. **Sex chips** cannot be deselected once chosen ("Unknown" is the neutral choice).
7. **Pet Detail** wellness rings and insights are still the wireframe's illustrative sample, already labelled as examples. Not changed.
8. Lint baseline from `docs/visual-qa/RESULTS.md`: 0 errors, 24 warnings. Do not add errors.

## 8. Next steps

1. Confirm what is applied: run the audit prompt below.
2. Build (`./gradlew :app:assembleDebug :app:lintDebug`, JDK 17 or 21) and fix any errors.
3. Run the test checklist in `docs/PHASE1_GUIDE.md` section 5 (functional + TalkBack + font size + light/dark).
4. Capture screenshots with `capture_pets.py` (light, dark, font scale 1.3 and 2.0) and add notes to `docs/visual-qa/RESULTS.md`.
5. Open a PR. In the description, list the three shared files edited so teammates can rebase.
6. Later, in separate PRs: delete the dead code (risk 4), and ask Zel to stop hard-coding the adb path in `docs/visual-qa/capture.py`.
7. Phase 2 (5.7 Pet Passport) is built and merged (PR #6). It follows the same pattern (`PassportScreen.java`, two new `PetScreenHost` methods `dial` and `shareText`, seven new `Pet` keys, state still held by `MainActivity`). Results and gaps are in `docs/visual-qa/RESULTS.md`. The dead `ReferenceScreens.passport()` and `petSummary()` were removed in a separate cleanup PR. Still to do: the team questions in section 9.
8. Phase 3 (5.6 Pet Timeline) is built and merged (PR #11), same pattern again. `TimelineEntry.java` and `TimelineBuilder.java` are plain Java (no Android or Firebase types; `now`, time zone and locale are passed in), so `TimelineBuilderTest` can check the rules. `TimelineScreen.java` only draws. `MainActivity.showTimeline()` collects the selected pet's care logs (local, matched with `entryPetId`), reminders from `BackendHub.get().reminders()` and documents from `BackendHub.get().documents()` after `watchDocuments(petId)`. The screen listens with `BackendHub.observe` while attached and stops on detach. `PetUi` gained one overload, `choiceChips(..., maxPerRow, ...)`. Results and gaps are in `docs/visual-qa/RESULTS.md`. Still to do: remove the old `ReferenceScreens.timeline()` and `timelineEntry()` in a separate cleanup PR, and the questions below.
9. Phase 4 (5.1 Paperless Inbox) is built on `leon/5-1-paperless-inbox` (draft PR #14, not merged yet). New files: `PaperlessInboxScreen.java`, `DocumentFileStore.java`, and the plain-Java `DocumentRules.java`, `LocalDocument.java` and `LocalDocumentRepository.java` (tests: `DocumentRulesTest`, `LocalDocumentRepositoryTest`; run `./gradlew testDebugUnitTest`). Shared files touched, so teammates can rebase: `MainActivity.java` (a `documentPicker` launcher, `showAddDocument()`, the `"Add Document"` route and back target, and phone documents added to `timelineEntries`), `PhaseTwoScreens.java` (one line: the "Add Document" button on Pet Records now opens the form), `DocumentsScreen.java` (phone documents listed, opened and deleted next to the online ones), `TimelineScreen.java` (one banner string) and `res/xml/file_paths.xml` (new `docs` path). The documents list stays on `"Paperless Inbox"`. Checked on an emulator: PDF and image saves, oversize and empty files, open, delete, rotation. Not checked: two pets with the same name, and the TalkBack "Delete" action. Still to do: the questions below.
10. Phase 5 (3.1 Care Circle) is built and merged (PR #19), same pattern again. New files: `CareCircleScreen.java`, and the plain-Java `Caregiver.java`, `CaregiverRules.java` and `CaregiverRepository.java` (tests: `CaregiverRulesTest`, `CaregiverRepositoryTest`; run `./gradlew testDebugUnitTest`, 94 tests pass). The only shared file touched is `MainActivity.java`: a `"Care Circle"` route (placed before the `ReferenceScreens` route) and `showCareCircle()`. Every place that opened the old sample "Care Circle" screen now opens the new one. Checked on an emulator: see CLAUDE.md §11. Still to do: the questions below, and one listen with TalkBack on a real phone (the "Cancel invite" label is checked by `CareCircleAccessibilityTest`; the spoken output is not).
11. Instrumented tests were added after Phase 5: `app/src/androidTest/java/com/purrfolio/mco1/CareCircleAccessibilityTest.java` (4 tests). They need an emulator or phone and run with `./gradlew :app:connectedDebugAndroidTest`; `testDebugUnitTest` does not run them. `app/build.gradle.kts` changed for this (shared file, so teammates can rebase): a `testInstrumentationRunner`, two `androidTestImplementation` libraries, and the Kotlin `exclude` rule now skips configurations whose name starts with `_internal` (it broke Android's test runner). The app's own configurations are unchanged.
12. Care Circle roles are no longer a fixed `IS_OWNER = true`. New: `ViewerRoleRepository.java` (plain Java; one role per pet under the preferences key `viewer_roles`, Owner when nothing is saved; tests: `ViewerRoleRepositoryTest`). `CaregiverRules.canManage` now takes a role and allows only Owner; an unknown saved role becomes Family, never Owner, and a broken `viewer_roles` string counts as nothing saved. `CareCircleScreen` takes the viewer's role in its constructor: a non-owner sees no Invite button and no cancel action, plus the line "You're helping as <role>. Only the owner can invite or cancel." The only shared file touched is `MainActivity.java` (`showCareCircle()` passes the role and re-checks it in the invite and cancel callbacks, and a debug-only `previewRole` read from `--es preview_role`). Nothing saves a non-Owner role yet, so every phone still behaves as Owner; the role is saved when invites can be accepted on a caregiver's own phone. 116 unit tests and 8 instrumented tests pass.

**Audit prompt for the start of a session:**

> Read docs/HANDOFF.md, CLAUDE.md and docs/PHASE1_GUIDE.md. Do not edit any files. Compare them with the current branch and tell me: (1) which Phase 1 files exist, (2) which of the 9 MainActivity edits in step 8 of the guide are done, (3) what is left, in order.

## 9. Open questions for the team (not blockers)

- Add Pet form layout, decided (Leon, 2026-12-03): keep the single-column form, with labels above the fields and Weight and Sex stacked. It suits narrow phones, a 2.0× font size and the TalkBack reading order. The wireframe's side-by-side Weight and Sex is not restored.
- Add a `strings.xml` (one dedicated PR) or keep strings inline?
- 5.7 Pet Passport, for Paoski (`feat/emergency`): port that branch to Java, or rebase it onto the keys now in `Pet`? Is a single `medicalInfo` field acceptable instead of separate Allergies and Medications?
- 5.7 Pet Passport, for the owner of Pet ID QR: Share Passport now shares text and no longer opens "Pet ID QR". Is that okay?
- 5.7 Pet Passport, decided (Leon, 2026-12-03): it is okay that `PetScreenHost` and `MainActivity` gained `dial` and `shareText`. The call uses `ACTION_DIAL`, so the user presses call and no permission is needed.
- 5.7 Pet Passport, for everyone: should the Vaccinations row stay a "Sample document" link?
- 5.6 Pet Timeline, for Erick: do the local pet ids (`id` in `purrfolio_demo`) match the Firestore `pets/{petId}` documents, and do the rules (`members`) allow reading reminders and documents for them? Without that the timeline shows only care logs. Also: is it intended that `app/google-services.json` is now tracked (`.gitignore` still lists it)?
- 5.6 Pet Timeline, decided (Leon, 2026-12-03): the `showTimeline()` route in `MainActivity` comes before the `ReferenceScreens` route on purpose, so the Home summary card and the dock's "Care" cell open the real timeline instead of a sample one.
- 5.6 Pet Timeline, for the owner of `styles.xml`: the dock labels are clipped at font scale 2.0× on every screen. Who owns the fix?
- 5.1 Paperless Inbox, decided (Leon, 2026-12-03): yes. Documents saved on the phone are listed on the Documents screen next to the online ones (marked "On this phone", with open and delete), and the Records screen's "Recent Documents" shows the pet's two newest real documents (phone and online). The sample rows, with their "Sample documents" label, only show when the pet has none. Built in PR #18. It touched `DocumentsScreen.java` and `PhaseTwoScreens.java`, so their owners may want to look.
- 5.1 Paperless Inbox, decided: phone documents are local only by design. They are not uploaded, not shared with Care Circle members, and they disappear if the app's data is cleared. Each phone starts fresh.
- 3.1 Care Circle, for the owner of `PhaseTwoScreens` (11.1 and 11.2): "Care Circle Access" still shows the sample "Mom's access" screen and "Activity Log" still shows sample entries, not the people actually invited. Should they read the saved caregivers later?
- 3.1 Care Circle, decided (Leon, 2026-12-03): the `"Care Circle"` route in `MainActivity` comes before the old one on purpose, so the pet options menu, the Pet Profile row, Home and More all open the new screen.
- 3.1 Care Circle, decided (Leon, 2026-12-03): the invite text keeps "Purrfolio" in title case, as the rest of Leon's modules do. Other screens that write "PURRFOLIO" are not changed.
- 3.1 Care Circle, decided (Leon, 2026-12-03): invites stay local for now. They are saved on this phone only, nobody can accept them in the app, and they keep the "Pending (preview)" label. Syncing them through Firebase would need a pet document, per-member roles and invite records in `firestore.rules`, so it should be revisited with the owner of the rules and of sign-in if real invites are wanted. The viewer role is already stored per pet (`ViewerRoleRepository`), ready for that day.
