# LOKIVA AI: Stages 1 to 3
## Firebase setup (needed before it builds)
1. In the Firebase console, create a project and add an Android app: `com.lokiva.ai`.
2. Add your SHA-1. In Android Studio's terminal: `gradle signingReport`, or use the Gradle panel.
3. Authentication > Sign-in method > enable Google.
4. Download `google-services.json` AFTER steps 2 and 3, and put it in the `app/` folder.
5. Add your release key's SHA-1 too before publishing.

## Run
Open the folder in Android Studio (JDK 17, Gradle 8.9), then Run or Build APK.

## Offline chat (Stage 3)
1. Use a real arm64 Android phone (the build excludes x86 emulators).
2. Download `Qwen3-0.6B.litertlm` from https://huggingface.co/litert-community/Qwen3-0.6B
3. In the app: Chat > Choose model file.

Chat history is kept in memory only. Chat does not use credits yet.

This code has not been compiled. Change limits in `Config.kt`.
