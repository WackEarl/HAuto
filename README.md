# HAuto

An Android Auto media-browser application that exposes whitelisted Home Assistant actions and status sensors through the classic Android Auto media browsing interface (`MediaBrowserServiceCompat` + `MediaSessionCompat`).

## Setup

1. In Home Assistant, open your user profile (recommended: a dedicated non-admin user) and create a **Long-Lived Access Token**.
2. Open **HAuto** on your phone.
3. Enter your Home Assistant HTTPS URL (plus an optional HTTPS fallback URL) and paste the token. The token is encrypted with an Android Keystore AES-256-GCM key and is never displayed again after saving.
4. Tap **Speichern** and **Verbindung testen**.
5. Tap **Einträge wählen** to load your Home Assistant entities, search/filter by domain, select the entities to expose in Android Auto, optionally rename or reorder them, and save.

## Whitelist & Security Model

- Only explicitly allowed services can be configured and invoked:
  - `light.turn_on`, `light.turn_off`
  - `switch.turn_on`, `switch.turn_off`
  - `input_boolean.turn_on`, `input_boolean.turn_off`
  - `scene.turn_on`
  - `script.turn_on`
  - Read-only status: `sensor`, `binary_sensor`
- `toggle` services and sensitive domains (`lock`, `alarm_control_panel`, `cover`, `climate`, `button`, etc.) are rejected by the validator and excluded from the picker.
- Android Auto receives generated opaque media IDs; raw entity IDs or services from incoming playback requests are never executed.
- Cleartext HTTP traffic is disabled (`usesCleartextTraffic="false"`), backups are disabled (`allowBackup="false"` + data extraction rules), and tokens/authorization headers are never logged.

## Example Internal Menu Configuration

The picker stores selections as a validated JSON whitelist internally:

```json
{
  "tabs": [
    {
      "title": "Schalten",
      "items": [
        {
          "title": "Example Light an",
          "action": {
            "domain": "light",
            "service": "turn_on",
            "entity_id": "light.example"
          },
          "group_title": "Example Light"
        },
        {
          "title": "Example Light aus",
          "action": {
            "domain": "light",
            "service": "turn_off",
            "entity_id": "light.example"
          },
          "group_title": "Example Light"
        }
      ]
    },
    {
      "title": "Status",
      "items": [
        {
          "title": "Example Door",
          "status": {
            "entity_id": "binary_sensor.example_door",
            "map": { "on": "offen", "off": "zu" },
            "device_class": "door"
          }
        }
      ]
    }
  ]
}
```

## Building and Testing

Requirements: JDK 21 and Android SDK (API 37 platform + Build Tools 36.0.0).

```bash
./gradlew clean test lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## License

MIT — see [LICENSE](LICENSE).
