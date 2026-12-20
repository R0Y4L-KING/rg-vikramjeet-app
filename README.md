# RG Vikramjeet - Android app

Website ka native Android wrapper: **AndroidX + Material 3**, Gradle build,
GitHub Actions se signed APK.

## Kya hai andar

- `AppCompatActivity` + Material 3 theme, SplashScreen API (Android 12 style splash)
- SwipeRefreshLayout - page ko neeche kheencho to reload
- WebView: JavaScript, cookies, third-party cookies, media autoplay, file upload
- Offline page (`assets/offline.html`) - net na ho to apna page + Retry button
- Download manager, external links (UPI/WhatsApp/Telegram/tel) phone ki app me
- Back button web history follow karta hai
- Montserrat font, adaptive icon

## App ki settings badalna

Sab kuch `gradle.properties` me hai - code chhedne ki zaroorat nahi:

```properties
APP_NAME=RG Vikramjeet
APP_URL=https://runx.codexstudy.us.ci/rg/
APP_HOST=codexstudy.us.ci
APP_VERSION_CODE=1
APP_VERSION_NAME=1.0
```

Package name badalna ho to `app/build.gradle` me `namespace` + `applicationId` badlo.

## APK kaise banega

GitHub Actions khud build karta hai:

1. `main` branch par push karo
2. **Actions** tab -> "Build APK" -> latest run
3. Neeche **Artifacts** se `apk` download karo

Local build (Android Studio ya `gradle` installed ho to):

```bash
gradle assembleRelease
```

## Signing

APK tumhari apni key se sign hota hai. GitHub repo ke **Settings -> Secrets and variables -> Actions** me ye secrets hone chahiye:

| Secret | Value |
| --- | --- |
| `KEYSTORE_B64` | `base64 -w0 MODAPPSKING.jks` ka output |
| `KEY_ALIAS` | `modappsking` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_PASSWORD` | key password |

Secret na ho to APK **unsigned** banega (install nahi hoga).

Keystore kabhi repo me commit mat karo - `.gitignore` me already hai.
