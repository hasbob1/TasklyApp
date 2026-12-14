# Noor (نور) - Islamic Smart Companion

Mobile Computing project, phase 1 and phase 2.

- `android/` native Android app: Kotlin, Jetpack Compose, Room, DataStore, Intents, LLM agent, JUnit and Mockito tests.


## Features
- Prayer times by location with reminder notifications.
- Daily adhkar with counters and daily progress.
- Islamic assistant powered by Gemini. It works as an agent: it calls tools in a loop to read prayer times, search the Quran, fetch ayat and hadith, update adhkar counters, toggle reminders and open screens.
- Several saved chats that survive restarts.
- A card on the Android home screen opens the Flutter version through an Intent.

## Run the Android app
1. Open the `android` folder in Android Studio and wait for the Gradle sync.
2. Put the Gemini key in `app/src/main/java/com/noor/app/agent/GeminiKey.kt`.
3. Run on a device or emulator (API 26+).
4. Tests: `./gradlew testDebugUnitTest`.


1. Put the Gemini key in `flutter_app/lib/gemini_key.dart`.



## Data sources
Prayer times: Aladhan. Quran and tafsir: AlQuran Cloud. Hadith: fawazahmed0 hadith-api.
