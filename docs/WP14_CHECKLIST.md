# WP14 hardware test checklist

Run by the human only. The lead never marks an item as working. Build: "Test APK (bundled, debug)" workflow on main (D72). Log level Debug. After each session: Share readings (CSV) and Share log from settings.

## Session 1: takeover of a running sensor (plan section 6: WP14 starts with a takeover)

Spare sensor, started by Abbott's app. Force-stop or uninstall the Abbott app first.

- [ ] Scan: the app sends A8 (sensor already running), not A0. Screen text and any error code (B1, D47).
- [ ] Pairing and first realtime reading. Activation time from the A8 answer matches the real start.
- [ ] Value, trend arrow and age on the home screen; compare with a fingerstick.
- [ ] Backfill (D44, D45): about 10 rounds of Stop, reopen, wait 5 minutes. Log shows plan, pages and clinical records. Oldest minute that comes back. Sequence 3 answered or not.
- [ ] Keystore-encrypted prefs survive an app restart (D40).
- [ ] Foreground notification; Stop drops the link only, the sensor keeps running.
- [ ] Optional: hand the sensor back to Abbott's app.

## Session 2: 24-hour soak (plan)

- [ ] Readings every minute for 24 hours, gaps filled by backfill. No-data watchdog reconnects (D43).
- [ ] Widget on a real home screen; 6-minute redraw alarm (D56, D58).

## Any time

- [ ] Touch and keyboard: Ctrl+E, Ctrl+L, Ctrl+comma, Ctrl+N, F5; Meta+/ list (D55).
- [ ] Insets under real system bars, landscape, display cutout (D67).
- [ ] userImport: ZIP import of the real material through the system picker, then the restart (D53).
- [ ] Provider app (D64): install it, FreiStil userImport copies once and restarts; also when the provider app was never opened (stopped state).
- [ ] Health Connect (D66, D68, D70): permission dialog, rationale screen opened by Health Connect, real writes, delete of an unknown client record ID is no error, real read of other apps, own records left out, Android 12/13 install-or-update case, merged HealthDataSdkService.
- [ ] Go/no-go for WP20 (D60): which CGM apps write glucose to Health Connect (Abbott, Dexcom, Juggluco, xDrip+).

## Last: fresh activation (plan)

- [ ] A new sensor: A0 starts its 14-day life. Only after Session 1 works.
