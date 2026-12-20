# Grammar Genius (Native Android / Kotlin)

A native Android application built with **Kotlin & Jetpack Compose (Material 3)** for learning English vocabulary and sentences, featuring AI-powered grammar correction, sentence analysis, image-to-sentence breakdowns, and interactive vocabulary quizzes powered by Google Gemini.

## Features

- **AI Grammar Corrector**: Real-time grammar correction with side-by-side diff explanations, one-tap copy, and **in-place text replacement** when launched from Android's text selection menu (*"Fix with Grammar Genius"*).
- **Sentence Analysis & Collection**: Analyze any English sentence (or highlight text from another app via *"Analyze with Grammar Genius"*), view meaning, difficulty, category, and translation, and save/delete sentences in local Room storage.
- **Image Analysis & Cropper**: Pick from Gallery, capture with Camera, or share an image directly from any app (`ACTION_SEND`), crop to the exact text region, and get sentence-by-sentence translations and grammar breakdowns.
- **Vocabulary & Pronunciation**: Built-in sample words, live Dictionary API search (`dictionaryapi.dev`), AI multi-meaning definitions via Gemini, and audio/TTS pronunciation playback.
- **AI Vocabulary Quiz**: Configurable question count (3–15) and difficulty (`Easy` to `Native`) with instant feedback and score summary.
- **Settings & Theming**: Gemini API key management, selectable Gemini model (`gemini-3-flash-preview`, `gemini-2.5-flash`, `gemini-2.0-flash`), translation language selector, and System / Light / Dark theme support.

## Building & Running

1. Ensure Android SDK (API 36) and JDK 21 are installed.
2. Optionally add a fallback API key to `local.properties` (gitignored):
   ```properties
   sdk.dir=/path/to/Android/Sdk
   GEMINI_API_KEY=your_api_key_here
   ```
   (You can also configure your API key directly inside the app's **Settings** screen.)
3. Build and install on a connected ADB device:
   ```bash
   ./gradlew assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
4. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
