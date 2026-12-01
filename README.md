# Deftero Alarm 📻

An Android alarm clock that plays **ERT's Deftero Programma live** when it's time to wake up
(`https://radiostreaming.ert.gr/ert-deftero`).

## What it does

| | |
|---|---|
| Toggle | On / off, with a countdown: "Waking up in 7 hours and 23 minutes" |
| Time & days | Pick a time (24-hour) and days. "Once" switches itself off afterwards |
| WiFi | If **there's no internet**: turns WiFi on (if it's off) and waits. Empty field → any known network. With a name → connects to that one (if it can't within 1 minute, it accepts any other network with internet) |
| Volume | Linear **0% → 85% over 10 minutes**, starting when sound is first heard. The phone's "Alarm" channel is set to max and restored afterwards |
| Fallback | If the stream isn't playing within **2 minutes** → the phone's alarm sound (or a built-in soft "ding-dong") with the same fade-in. If the stream drops while playing, it retries 3 times |
| Stop | On the alarm screen (also shows over the lock screen), in the notification and on the main screen. Stops by itself after 1 hour |
| Stats | `stats.json` with every wake-up. In the app: average, last, a chart and "Share JSON" |

## Build & install

1. Android Studio (Ladybug or newer) → **Open** → the `DefteroAlarm` folder.
2. Wait for the Gradle sync.
3. Connect the phone with USB debugging and press **Run ▶**,
   or **Build → Build APK(s)** and copy `app/build/outputs/apk/debug/app-debug.apk` to the phone.

## First run

The "SETUP NEEDED" card shows what's missing. Tap "Open" on each:
- **Location permission** – Android requires it to see WiFi network names.
- **Notifications** and **full-screen notifications** (Android 14+).
- **Battery optimization** → exempt the app. On Xiaomi/Huawei/Samsung also check "Autostart" / "Unrestricted battery".

Then press **Test now** (it doesn't count towards the stats).

## Why targetSdk 28

From Android 10 onwards, apps targeting newer Android versions **can't** turn WiFi on
or silently connect to a saved network. With `targetSdk = 28` this is still allowed.
Consequences:
- It can't be published on the Play Store (fine for personal use).
- On install/first launch you may see "This app was built for an older version of Android" or a Play Protect warning → "Install anyway" / OK.
- Connecting to a **specific** network only works if it's already saved on the phone. The name is case-sensitive. On some very recent Android versions the manufacturer may ignore it; the phone then connects to whichever known network it finds anyway.

## stats.json

Located at `/data/data/gr.deftero.alarm/files/stats.json` (get it with "Share JSON").

```json
{
  "version": 1,
  "summary": {
    "count": 12,
    "avgSecondsToDismiss": 263,
    "medianSecondsToDismiss": 240,
    "lastSecondsToDismiss": 198,
    "radioCount": 11,
    "fallbackCount": 1,
    "avgSecondsToDismissByWeekday": { "Monday": 310, "Tuesday": 220 }
  },
  "events": [
    {
      "scheduledFor": "2026-10-29T07:00:00+02:00",
      "firedAt": "2026-10-29T07:00:00+02:00",
      "weekday": "Thursday",
      "internetAtStart": false,
      "wifiWasEnabled": false,
      "wifiTurnedOn": true,
      "ssidWanted": "",
      "secondsToNetwork": 9,
      "ssidConnected": "MyHome",
      "secondsToAudio": 12,
      "firstSource": "radio",
      "dismissedAt": "2026-10-29T07:03:30+02:00",
      "secondsToDismiss": 210,
      "secondsListened": 198,
      "volumePercentAtDismiss": 28,
      "sourceAtDismiss": "radio",
      "dismissedVia": "app"
    }
  ]
}
```

- `secondsToDismiss`: from the moment the alarm went off until "Stop" (the main stat).
- `secondsListened`: how long sound was audible.
- `dismissedVia`: `app`, `notification`, `timeout` (1 hour).

## Things you might want to change

All at the top of `AlarmService.kt`:
`STREAM_URL`, `RAMP_MS` (10 min), `MAX_VOLUME` (0.85), `FALLBACK_AFTER_MS` (2 min), `AUTO_STOP_MS` (1 hour).
