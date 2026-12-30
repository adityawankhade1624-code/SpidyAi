# SPIDY AI - Phase 1 2 

Project structure, theme, navigation and Home UI. No Gemini or voice yet.

## Build in Android Studio (recommended)
1. Open the `SpidyAI` folder in Android Studio (Ladybug or newer).
2. Let Gradle sync. Android Studio will create the Gradle wrapper.
3. Run the `app` configuration on a device or emulator (minSdk 26).

## Build from the command line
1. Install Gradle 8.7+ and the Android SDK (command-line tools, platform 34).
2. Set `ANDROID_HOME` to your SDK path.
3. From the project root run:
   `gradle wrapper --gradle-version 8.7`
   `./gradlew assembleDebug`
4. APK output: `app/build/outputs/apk/debug/app-debug.apk`

Note: Termux can run Gradle, but the Android SDK build tools (aapt2) are hard to set up on Termux. For reliable APKs, use Android Studio or a CI build.
