# Android-приложение Deutsch lernen

Приложение со встроенным WebView: показывает сайт https://6709lol.github.io/deutsch/ внутри себя, без браузера.
Озвучка и микрофон работают через Android (TextToSpeech и SpeechRecognizer), см. `app/src/main/assets/bridge.js`.
Уроки и разделы приходят с сайта, поэтому для них APK пересобирать не нужно.

APK собирает GitHub Actions (`.github/workflows/android.yml`) при изменениях в этой папке
и выкладывает его в Releases: https://github.com/6709Lol/deutsch/releases/latest/download/Deutsch-lernen.apk

Ключ подписи хранится в секретах репозитория `ANDROID_KEYSTORE_B64` и `ANDROID_KEYSTORE_PASSWORD`.
Его отпечаток указан в https://6709lol.github.io/.well-known/assetlinks.json
