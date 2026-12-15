# Android-приложение Deutsch lernen

Оболочка (Trusted Web Activity), которая открывает сайт https://6709lol.github.io/deutsch/ в Chrome на весь экран.
Уроки и разделы приходят с сайта, поэтому для них APK пересобирать не нужно.

APK собирает GitHub Actions (`.github/workflows/android.yml`) при изменениях в этой папке
и выкладывает его в Releases: https://github.com/6709Lol/deutsch/releases/latest/download/Deutsch-lernen.apk

Ключ подписи хранится в секретах репозитория `ANDROID_KEYSTORE_B64` и `ANDROID_KEYSTORE_PASSWORD`.
Его отпечаток указан в https://6709lol.github.io/.well-known/assetlinks.json
