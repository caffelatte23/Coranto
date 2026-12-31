<h1 align="center">Coranto</h1>

<p align="center">
  <strong>A calm, local-first tech news reader for Android.</strong><br>
  Browse your own RSS feeds as visual cards in chronological order — no algorithms, no ads, no accounts.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/platform-Android%2010%2B-3DDC84.svg" alt="Platform: Android 10+">
  <img src="https://img.shields.io/badge/language-Kotlin-7F52FF.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg" alt="UI: Jetpack Compose">
</p>

---

Coranto is a personal Android app for skimming technical articles from feeds you choose. Articles open directly on their original site via Chrome Custom Tabs, and all feed data lives on your device with no backend server.

> [!NOTE]
> Coranto is currently pre-1.0 and is not distributed on app stores. Build and sideload it directly from source.

## Features

- **Visual card stream** — Skim new articles in chronological order with large image cards and compact rows, filter by topic chips, and pull to refresh.
- **Native web reading** — Open any article on its original site in Custom Tabs.
- **Read later & read state** — Bookmark articles for later or mark them as read via long-press menus or swipe gestures on the home feed.
- **Feed & OPML management** — Add sources via URL, Android share sheet, curated suggestions, or OPML import, and export subscriptions as OPML.
- **On-device search** — Search fetched articles locally by title, summary, or source name.
- **Customization** — Configure theme, font size, background refresh interval, and notifications.
- **Optional Claude handoff** — Long-pressing an article offers a "Discuss with Claude" action that simply passes the article title and URL to the Claude app. Coranto never calls AI APIs or requires API keys.

See [CHANGELOG.md](CHANGELOG.md) for recent changes.

## Architecture

| Module | Description |
| --- | --- |
| `:core` | Pure JVM domain logic and formatting rules (enforces ≥ 98% line coverage) |
| `:data` | Local database, RSS/feed fetching, and OPML import/export |
| `:app` | Jetpack Compose UI, Custom Tabs integration, and settings |

## Getting Started

### Prerequisites

- **Android 10+ (API 29+)** device with USB debugging enabled
- **Android SDK** (`ANDROID_HOME` configured)
- **[mise](https://mise.jdx.dev/)** for toolchain setup

### 1. Install toolchain

```sh
git clone https://github.com/caffelatte23/Coranto.git
cd Coranto
mise install
```

### 2. Create a release signing key

```sh
mkdir -p ~/.coranto
keytool -genkeypair -v -keystore ~/.coranto/release.jks -alias coranto \
  -keyalg RSA -keysize 2048 -validity 10000
```

Create `~/.coranto/signing.properties`:

```properties
storePassword=<keystore-password>
keyAlias=coranto
keyPassword=<key-password>
```

If you store passwords in 1Password, you can use `op://` secret references instead:

```properties
storePassword=op://Private/Coranto/storePassword
keyAlias=coranto
keyPassword=op://Private/Coranto/keyPassword
```

> [!WARNING]
> Never commit keys or passwords to the repository. Losing `release.jks` prevents upgrading the installed app in place.

### 3. Build and install

```sh
# Standard signing.properties
mise run release

# Or with 1Password CLI
op run --env-file="$HOME/.coranto/signing.properties" -- mise run release
```

For a debug build, run `mise run install`.

## Development & Testing

```sh
hk install                  # Enable Git hooks
mise run check              # Format check, detekt, Android Lint, unit tests, coverage, release build, actionlint
mise run format             # Auto-format code
mise run e2e                # Run E2E tests on a Gradle-managed emulator (Pixel 6, Android 16)
./gradlew :koverHtmlReport  # Generate HTML coverage report
```

See [AGENTS.md](AGENTS.md) for detailed development conventions, test layers, and design references.
