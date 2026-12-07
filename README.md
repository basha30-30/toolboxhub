# ToolBoxHub

ToolBoxHub is an all-in-one utility suite with **40 tools across 7 categories** (Image, PDF, Text, Calculators, QR Code, Developer, and optional AI Tools), built as a native **Android (Kotlin + Jetpack Compose)** application with adaptive layouts for phones, tablets, and ChromeOS desktops, plus a static public companion website in `public/`.

## Highlights
- **Zero Login & Privacy-First:** All 34 local/non-AI utilities work offline/on-device without registration.
- **No Exposed API Keys or Paid Dependencies:** No secret keys are bundled in the app. AI Tools optionally connect to a user-provided HTTPS backend endpoint.
- **Built-In Legal Pages:** About, Contact, Privacy Policy, Terms of Service, and Disclaimer are included both inside the Android app and as static HTML pages in `public/`.

## Building the Android App
- **Debug APK Build Command:** `gradle :app:assembleDebug`
  - **Output Directory:** `app/build/outputs/apk/debug/`
- **Release AAB / APK Build Command** (requires `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables):
  - `gradle :app:bundleRelease` → Output Directory: `app/build/outputs/bundle/release/`
  - `gradle :app:assembleRelease` → Output Directory: `app/build/outputs/apk/release/`
- **Unit Tests:** `gradle :app:testDebugUnitTest --tests com.example.ExampleUnitTest`

## Deploying the Static Public Site on Cloudflare Pages
1. Push this repository to GitHub.
2. Connect the repository in **Cloudflare Pages**.
3. Use these settings:
   - **Framework preset:** `None`
   - **Build command:** *(leave blank)*
   - **Build output directory:** `public`
4. Update the domain URLs in `public/sitemap.xml` to match your custom domain or `*.pages.dev` URL.

> **Note:** Cloudflare Pages hosts the static HTML landing site, legal pages, `sitemap.xml`, and `robots.txt` from `public/`. Because the interactive 40-tool engine is written in native Android Kotlin/Jetpack Compose, distributing the interactive app uses the Android APK/AAB build above.
