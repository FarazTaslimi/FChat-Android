# FChat Android

Native Android app for FChat, written from scratch in Kotlin and Jetpack Compose.

This first version has the sign-in screen only:

- Dark and light themes.
- English and Persian with right-to-left layout.
- Real FChat backend login: email -> 6-digit code -> display name for new accounts.
- Session token saved on the device and checked with `GET /api/auth/me` on start.

## Build

```sh
pip install fonttools==4.69.1
python scripts/fetch_fonts.py --out app/src/main/res/font
gradle assembleDebug
```

Create `local.properties` with the SDK path and the FChat app key:

```text
sdk.dir=/path/to/android-sdk
fchat.apiKey=PASTE_YOUR_FCHAT_API_KEY_HERE
```

GitHub Actions builds a debug APK on every push to `main` and uploads it as
the `fchat-debug-apk` artifact. The key comes from the `FCHAT_API_KEY` secret.

## Layout

- `app/src/main/java/com/fchat/mobile/MainActivity.kt`
- `app/src/main/java/com/fchat/mobile/ui/LoginScreen.kt` (screen and local state)
- `app/src/main/java/com/fchat/mobile/ui/Strings.kt` (English and Persian text)
- `app/src/main/java/com/fchat/mobile/ui/Theme.kt` (dark and light colors)
- `app/src/main/java/com/fchat/mobile/data/Api.kt` (OkHttp client for the FChat API)
- `app/src/main/java/com/fchat/mobile/data/Prefs.kt` (session, language, theme storage)
- `app/src/main/res/drawable/ic_*.xml` (Lucide icon paths)
- `scripts/fetch_fonts.py` (downloads and cuts the Inter and Vazirmatn fonts)

## Fonts and icons

The app does not use system fonts or Material icons.
The build script `scripts/fetch_fonts.py` gets Inter (English) and Vazirmatn
(Persian) from their official releases and cuts the fonts. Icons are drawn
from Lucide SVG paths. The Windows app runs the same script and uses the same
icon paths. See `THIRD_PARTY_NOTICES.md`.
