# Cricket Live

A clean, independent, ad-free native Android app built with **Kotlin** and **Jetpack Compose** for following live cricket scores across international, domestic, franchise league, and women's competitions.

## Features

- **OLED Dark Aesthetic**: True `#0B0D10` dark background, elevated `#161A22` preview cards, and crisp bold tabular score typography (`tnum`).
- **4-Tab Bottom Navigation**:
  - **Home**: Horizontal swipeable featured/live match carousel with dot indicators, followed by a vertical list of matches.
  - **Matches**: Sub-tabs (**Live**, **Recent**, **Scheduled**) with category filter chips (**All**, **International**, **Domestic**, **Leagues**, **Women**) and smart sorting (stale completed matches filtered out of Live; Recent newest-first; Scheduled soonest-first).
  - **News**: Clean, minimal placeholder keeping the app distraction-free.
  - **More**: Live API quota status, manual refresh button, theme/privacy details, and creator credit.
- **Cricbuzz-Inspired Match Cards**:
  - Header showing match/series line and category icon badge (Globe for International, Home for Domestic, Trophy for Leagues, `W` badge for Women).
  - Two clean tabular team rows with circular tinted badges, short team codes (e.g., `IND`, `AUS`, `ADS`, `MLS`), and bold right-aligned scores with overs (e.g., `167-5 (20)`).
  - Highlighted match status (emerald for live, teal for results) and direct **`SCORECARD`** / **`INFO`** action links.
- **Quota-Safe Manual Refresh**: Top bar refresh button + pull-to-refresh. Zero auto-polling so usage stays safely within CricketData.org's free **100 hits/day** quota.
- **Privacy First**: Zero ads, zero analytics, zero tracking — requests only the `android.permission.INTERNET` permission.

## API Configuration

This app uses [CricketData.org (CricAPI v1)](https://cricketdata.org/):

```text
GET https://api.cricapi.com/v1/currentMatches?apikey={KEY}&offset=0
```

No API key is hardcoded in the repository. It is injected at build time into `BuildConfig.CRICKET_API_KEY` from the `CRICKET_API_KEY` environment variable (`secrets.CRICKET_API_KEY` in GitHub Actions).

### Cloud APK Build (GitHub Actions)

1. Open **Settings → Secrets and variables → Actions** and add a repository secret named `CRICKET_API_KEY`.
2. Push to `main` (or trigger **Actions → Build Debug APK → Run workflow**).
3. Download the **`CricketLiveScore-APK`** artifact (`app-debug.apk`).

#### Smooth In-Place APK Updates
- **`versionCode`** automatically increments on every CI run (`100 + GITHUB_RUN_NUMBER`, `versionName = 1.0.<run_number>`) so Android never blocks updates as downgrades.
- **Stable Signing Key**: GitHub Actions automatically caches `~/.android/debug.keystore` across builds so every new APK installs cleanly over the previous version. For permanent off-cache control (e.g., if you keep builds longer than GitHub cache retention), optionally store a base64-encoded keystore in secret `DEBUG_KEYSTORE_BASE64`:
  ```bash
  base64 -w 0 ~/.android/debug.keystore
  ```

### Local Build

```bash
export CRICKET_API_KEY="your_cricapi_key_here"
./gradlew testDebugUnitTest assembleDebug
```

---

*Made with Love by Dharam Karhana 🇮🇳*
