# HAuto

An Android Auto media-browser application that exposes smart-home actions and status items through the classic Android Auto media browsing interface (`MediaBrowserServiceCompat` + `MediaSessionCompat`).

## Architecture

- `model`: Pure Kotlin browse-tree model (`MenuItem`, `BrowseTree`, `DummyMenuFactory`) enforcing Android Auto constraints (max 4 browsable root tabs, max depth 3, unique IDs, explicit on/off actions without toggles).
- `action`: Pure Kotlin action dispatcher (`ActionDispatcher`) and per-action debouncer (`ActionDebouncer`).
- `security`: Caller package validation (`CallerValidationPolicy`, `PackageValidator`) following the UAMP allowlist model; rejects unknown callers with `null` in `onGetRoot` and logs caller details in debug builds only.
- `service`: Thin `MediaBrowserServiceCompat` adapter (`HAutoMediaBrowserService`, `MediaItemMapper`) using local vector drawable URIs (`android.resource://`), `STATE_PAUSED`/`STATE_STOPPED` idle states, `STATE_ERROR` error reporting, and no audio focus.

## Current Milestone (M0 + M1)

M1 provides a self-contained dummy browse tree with no network calls for validating Android Auto media-browser rendering and interaction:

- **Garage**: Separate on/off dummy switch entries.
- **Status**: Dummy status entries rendered via subtitles.
- **Test**: Playable dummy action (updates session metadata with trigger timestamp), simulated error entry (`STATE_ERROR`), and a browsable folder trigger that counts `onLoadChildren` invocations.

## Building and Testing

Requirements: JDK 21 and Android SDK (API 37 platform + Build Tools 36.0.0).

```bash
./gradlew test assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## License

MIT — see [LICENSE](LICENSE).
