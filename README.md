# Cricket Live

A clean, independent, ad-free native Android app built with **Kotlin** and **Jetpack Compose** for following live international cricket scores across **Test**, **ODI**, and **T20I** formats.

## Features

- **OLED Dark Aesthetic**: True `#0B0D10` dark background with elevated `#161A22` match cards and crisp tabular score typography (`tnum`).
- **Format Filters**: Instant filtering via top pill chips — **All**, **Test**, **ODI**, and **T20I**.
- **Quota-Safe Manual Refresh**: Top bar refresh button + pull-to-refresh. Zero background polling so you stay safely within CricketData.org's free **100 calls/day** quota.
- **Match Detail Sheet**: Tap any match card to view all innings scores (with overs & calculated run rate), venue, date, and full status.
- **Privacy First**: Zero ads, zero analytics, zero tracking — requests only the `android.permission.INTERNET` permission.
- **Clear UI States**: Loading skeleton cards, contextual empty states, and actionable error states for missing API keys, network issues, non-`success` API responses, and daily quota limits.

## API Configuration

This app uses [CricketData.org (CricAPI v1)](https://cricketdata.org/):

```text
GET https://api.cricapi.com/v1/currentMatches?apikey={KEY}&offset=0
```

No API key is hardcoded in the repository. It is injected at build time into `BuildConfig.CRICKET_API_KEY` from the `CRICKET_API_KEY` environment variable.

### Cloud APK Build (GitHub Actions)

1. Open your repository **Settings → Secrets and variables → Actions**.
2. Create a new repository secret named `CRICKET_API_KEY` with your CricAPI key.
3. Push to `main` (or trigger **Actions → Build Debug APK → Run workflow**).
4. Download the compiled **`CricketLiveScore-APK`** artifact (`app-debug.apk`).

### Local Build

```bash
export CRICKET_API_KEY="your_cricapi_key_here"
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
