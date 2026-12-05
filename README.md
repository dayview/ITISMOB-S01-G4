# Purrfolio

**Your Pet's Life in Pawgress.** Purrfolio is an Android app that keeps everything about your pets in one place: profiles, care logs, reminders, documents, a shared timeline and a passport you can pull up in a hurry.

Built for the ITISMOB course (section S01, group 4) as the MCO1 project.

## Features

- **Pet profiles:** add, view and edit pets, and switch between several pets.
- **Care logs and reminders:** record care, schedule reminders, and see them on a calendar.
- **Unified timeline:** care logs, reminders and documents for one pet in a single list.
- **Pet Passport:** medical notes, vet, emergency contact and microchip details. Call the vet or share the passport as plain text.
- **Paperless Inbox:** keep pet documents on the phone and open or delete them later.
- **Care Circle:** invite family, sitters and vets, each with a limited role.
- **Sitter Mode:** create a seven-day link that shows a sitter the essentials in a web page. It can be turned off at any time.
- **Light and dark themes** that follow the system setting.

Some screens, such as the home schedule, show sample data. Care insights now count saved care logs for the selected pet; they do not assess health. Features that need a backend are labelled when they are previews. See [`PRODUCT.md`](PRODUCT.md) for what is built and what is not.

## Getting started

### Prerequisites

- [Android Studio](https://developer.android.com/studio) with an Android SDK (API 35)
- JDK 17 or 21 (Android Studio's bundled JDK works)
- An emulator or a phone running Android 7.0 (API 24) or newer
- Optional: Node.js, to run the sitter page tests

### Run the app

1. Clone the repository and open the folder in Android Studio.
2. Let Gradle sync.
3. Press **Run**.

Or build from the terminal:

```sh
./gradlew :app:assembleDebug
```

To start a Pixel 6 emulator, build, install and launch the app in one go (macOS; set `ANDROID_HOME` if your SDK is not in `~/Library/Android/sdk`):

```sh
./run-pixel6.sh
```

This needs an emulator named `Pixel_6`. Keep the terminal open while you use the emulator and press Ctrl+C when you are done.

### Firebase setup

Sign-in and Sitter Mode use Firebase (Authentication and Firestore). The Android config file is `app/google-services.json`. It is committed to this repository even though `.gitignore` lists it, so you do not need to create it. If you point the app at your own Firebase project, replace that file and the web config in `sitter-web/config.js`.

Everything else works offline with data stored on the device.

## Running tests

```sh
# Unit tests for the app
./gradlew :app:testDebugUnitTest

# Lint
./gradlew :app:lintDebug

# Tests for the sitter web page (needs Node.js)
node sitter-web/sitter.test.js

# Browser tests for site/ and sitter-web/
npm ci
npx playwright install chromium
npm run test:e2e
```

Instrumented accessibility tests live in `app/src/androidTest` and need a running emulator or device:

```sh
./gradlew :app:connectedDebugAndroidTest
```

The Android suite covers pet profiles, the timeline, passport, Care Circle, and the signed-out Sitter Mode gate. The Maestro flows in `maestro/flows/` exercise app navigation on a debug build:

```sh
maestro test maestro/flows
```

Maestro requires its CLI and a running emulator or device. The flows use the debug `preview_screen` launch extra. The sitter-link create and revoke sequence requires a signed-in test account and is listed in `maestro/flows/sitter-mode.yaml` for that setup.

For a native Playwright screen walkthrough and screenshots, install the debug app on an Android device, then run:

```sh
./gradlew :app:installDebug
cd e2e
npm install
npx playwright install android
npm run test:android
npm run report
```

Set `ANDROID_SERIAL` if more than one device is connected. The walkthrough checks nine debug preview screens, including real care insights and the password visibility toggle, and writes screenshots to `e2e/test-results/screens/` plus an HTML report. It does not sign in or exercise the owner and caregiver account journey; use the demo accounts for that recording segment.

## Project structure

```
app/                  Android app (Java, Android Views, minSdk 24)
  src/main/           Screens, repositories and resources
  src/test/           Local unit tests
  src/androidTest/    Instrumented tests
sitter-web/           Static web page that shows a Sitter Mode link
docs/                 Design notes, sitter-link docs, visual QA results
firestore.rules       Firestore security rules
firebase.json         Firebase Hosting and rules config
run-pixel6.sh         Helper script to launch the app on a Pixel 6 emulator
PRODUCT.md            Product purpose, scope and constraints
```

The app is plain Java with views built in code (no Compose). Each screen is its own class, such as `PetProfileScreen` or `PassportScreen`, and `MainActivity` handles navigation.

## Documentation

- [`PRODUCT.md`](PRODUCT.md): who the app is for, what is built, and the constraints.
- [`docs/sitter-links.md`](docs/sitter-links.md): how Sitter Mode links work and how to deploy them.
- [`docs/visual-qa/`](docs/visual-qa/): screen checklists, emulator captures and asset credits.
- [`docs/phase1/HANDOFF.md`](docs/phase1/HANDOFF.md): notes on the pet profile modules.

## Debugging tips

Debug builds can open a screen directly, which is handy for screenshots. Release builds ignore this, and it does not change saved data.

```sh
adb shell am start -n com.purrfolio.mco1/.MainActivity --es preview_screen 'Pet Passport'
```

Other values: `Welcome`, `Home`, `Pet Detail`, `Care`, `Pet Timeline`, `Care Circle`. For Care Circle you can add `--es preview_role Sitter` (or `Family`, `Vet`) to see the caregiver view.

## Contributing

1. Create a branch for your feature from `master`.
2. Make small, focused commits.
3. Check that `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passes.
4. Open a pull request into `master`.

Do not edit another teammate's module beyond a one-line change without talking to them first.

## Licenses and credits

The app bundles the Fredoka and Nunito fonts (SIL Open Font License) and Lucide icons (ISC). The license texts are in `app/src/main/assets/licenses/`. The repository does not yet have a license for the project's own code.
