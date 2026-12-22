<div align="center">
  <img src="docs/assets/logo.png" alt="Grammar Genius Logo" width="112" />
  <h1>GRAMMAR GENIUS</h1>
  <p><strong>Native Android AI grammar corrector, sentence analyzer, and vocabulary trainer</strong></p>
  <p>
    Fix English grammar in place from any app, break down sentences from text or photos, and save what you learn locally on your device. Built with Kotlin, Jetpack Compose, and Google Gemini.
  </p>

  <p>
    <a href="https://github.com/rafiathallah3/Grammar-Genius/releases/latest">
      <img src="https://img.shields.io/badge/VERSION-V1.0.0-22C55E?style=for-the-badge" alt="Version v1.0.0" />
    </a>
    <a href="https://github.com/rafiathallah3/Grammar-Genius/releases/latest">
      <img src="https://img.shields.io/badge/DOWNLOAD-ANDROID%20APK-2563EB?style=for-the-badge&logo=android&logoColor=white" alt="Download Android APK" />
    </a>
    <img src="https://img.shields.io/badge/ANDROID-8.0%2B%20(API%2026)-0F172A?style=for-the-badge" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/LICENSE-MIT-38BDF8?style=for-the-badge" alt="MIT License" />
  </p>

  <p>
    <a href="#download-and-setup">Download</a> &middot;
    <a href="#what-it-does">Features</a> &middot;
    <a href="#why-it-is-fast">Performance</a> &middot;
    <a href="#build-from-source">Build from Source</a>
  </p>
</div>

<p align="center">
  <img src="docs/assets/cover.png" alt="Grammar Genius Android App Preview" width="100%" />
</p>

---

## Download and Setup

1. Download the latest APK from [GitHub Releases](https://github.com/rafiathallah3/Grammar-Genius/releases/latest).
2. Open the `.apk` file on your Android device (Android 8.0 or newer) and allow installation from your browser or file manager if prompted.
3. Open **Settings** inside the app and paste your Google Gemini API key. You can get a free key from [Google AI Studio](https://aistudio.google.com/apikey) and choose between `gemini-3-flash-preview`, `gemini-2.5-flash`, or `gemini-2.0-flash`.

---

## What It Does

**In-place grammar correction.** Highlight text in any Android app, tap **Fix with Grammar Genius** in the system text selection menu, review the side-by-side diff and explanation, and replace the original text without switching apps.

**Sentence analysis and local collection.** Paste a sentence or send one from another app via **Analyze with Grammar Genius**. The app returns the meaning, difficulty level, category, and translation in your chosen language, and stores saved sentences offline in a local Room database.

**Image cropper and share-to-analyze.** Pick a photo from your gallery, shoot one with the camera, or share an image from another app (`ACTION_SEND`). Crop to the exact paragraph you care about to get sentence-by-sentence translations and grammar notes.

**Vocabulary lookup and pronunciation.** Browse built-in study words, search live definitions via `dictionaryapi.dev`, generate multi-meaning explanations with Gemini, and play audio or Android TTS pronunciation.

**Configurable AI vocabulary quiz.** Pick between 3 and 15 questions and set the difficulty from Easy to Native. Answers are checked immediately with a score summary at the end.

---

## Why It Is Fast

Most grammar tools on Android run inside a mobile browser, a WebView wrapper, or a cross-platform JavaScript bridge, and route every request through a third-party backend before reaching an LLM. Grammar Genius skips those layers:

| Layer | Grammar Genius (Native Android) | Web / Hybrid / WebView Apps |
| :--- | :--- | :--- |
| UI rendering | Compiled Kotlin + Jetpack Compose (Material 3) | JavaScript runtime or WebView DOM rendering |
| Network path | Direct OkHttp REST call from device to Gemini API | Client to vendor proxy server to LLM and back |
| System integration | Native Android `PROCESS_TEXT` and `ACTION_SEND` intents | Copy, switch apps, paste, copy result, switch back |
| Saved data | Local SQLite via Room and DataStore Preferences | Remote account sync required to load history |

Running natively keeps cold starts short, scrolling smooth on mid-range hardware, and your saved sentence collection available offline with zero account login.

---

## Build from Source

Requires **Android SDK (API 36)** and **JDK 21**.

```bash
git clone https://github.com/rafiathallah3/Grammar-Genius.git
cd Grammar-Genius
```

Optionally add a fallback key in `local.properties` (gitignored), or enter it later in the app's Settings screen:

```properties
sdk.dir=/path/to/Android/Sdk
GEMINI_API_KEY=your_api_key_here
```

Build, install on a connected ADB device, and run unit tests:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```
