# VOCALIS

VOCALIS is an Android AI voiceover studio built with Kotlin, Jetpack Compose, Firebase AI Logic, and Gemini text-to-speech.

## Android APK build

The GitHub Actions workflow at `.github/workflows/android-apk.yml` builds a debug APK on pushes to `main` or `master`, pull requests, and manual workflow dispatch.

### Build output

The workflow uploads an artifact named `vocalis-debug-apk`. Download it from the successful workflow run's Artifacts section.

## Railway backend

The Android application currently performs Gemini TTS requests from the Android client through Firebase AI Logic or a user-supplied Gemini API key. A Railway backend is a separate server component and must be implemented and configured before the Android app can use it. Do not deploy the Android Gradle project as a Railway web service.
