---
name: verify
description: Verify Duely changes end to end by driving the app on a headless emulator. Use after changing app code, before committing or bumping the version, or when asked to check that something works on a device.
---

Unit tests cover only `Billing.kt` and `Brand.kt`. Everything else (screens, storage, reminders, the page curl) is verified by **observing** it on the emulator: a claim counts once a `ui` line, a `state` line or a screenshot you opened shows it.

`device.py` in this folder drives the emulator; below, `d` stands for `.claude/skills/verify/device.py`, run from the repo root. `d --help` lists every command. It is pinned to its own emulator, `emulator-5590`, because the user's phone may also be attached and holds their real subscriptions. Send any raw `adb` call there too: `adb -s emulator-5590`.

## Steps

1. **List the claims.** Read the diff and write one observable claim per behaviour it changes, plus one for the nearest behaviour it could have broken. Done when every changed file maps to a claim or is noted as having no runtime effect.

2. **Build, test and boot**, in parallel:

   ```sh
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   d boot
   ```

   Done when Gradle prints `BUILD SUCCESSFUL` and boot prints `ready`. A failing test ends the run: report it.

3. **Observe each claim.** Install once per build, then seed and launch at a date that makes the claim visible:

   ```sh
   d install
   d seed Netflix:1799:2026-01-28 Figma:1600:2026-01-28 "Cloud Box:9900:2026-02-12:YEARLY"
   d launch --at 2027-01-25T09:30
   ```

   `launch` prints the screen as `label  [class x,y]`. Continue with `tap`, `day`, `type`, `ui`, `shot` and `state`. Open every screenshot you take with Read. Done when each claim is marked pass or fail with the line or image that shows it.

4. **Check the release build** if the diff touches Gradle files, dependencies, the manifest, resources, the shader, or anything looked up by name (enum `valueOf`, JSON keys). R8 and resource shrinking run only there:

   ```sh
   ./gradlew :app:assembleRelease
   d install release
   ```

   Release is not debuggable, so `seed` fails and `state` shows no stored data: add subscriptions through the UI. Done when the app launches, a subscription saves, and `state` shows `crash: none`.

5. **Clean up and report.** Run `d stop`, which deletes the emulator. Report each claim with its evidence, failures first, and name anything you could not observe.

## What to observe, by area

- **Dates and totals**: the app reads today's date once per process, so change the date through `launch --at`. Useful dates: the day of a renewal, the day after the last one (`$0.00`, `Nothing due`), a start on the 31st seen in February, and May 2027, which has six calendar rows and tighter spacing.
- **Calendar**: day cells are drawn on a canvas and absent from `ui`. Tap them with `d day 28`, or `d day 28 --long` to add on that day. An empty day opens the add sheet, one renewal opens its edit sheet, several open the popover. Stickers, checkmarks and the today marker need a screenshot.
- **Page flip**: `d motion 10` slows animations tenfold; then `d tap "Next month"` followed by `d shot flip` catches the page mid-curl. Restore with `d motion 1`.
- **Reduced motion**: `d motion 0` switches the app to its fade path, which is separate code. Check it for any animation change.
- **Edit sheet**: `d type name "Cloud Box"`, `d type price 12.50`, `d tap Save`, then `d state` for the stored JSON. Relaunch to confirm it loads.
- **Reminders**: they post once per day, on the first launch or alarm after 09:00, for renewals one and three days away. `seed` resets the once-per-day marker. `d state` lists posted notifications and the next alarm. Launch at 08:00 to confirm nothing posts early.
- **Storage format**: users update over existing data. Seed with the current format, install the changed build over it with `adb -s emulator-5590 install -r <apk>` (`d install` wipes data), and confirm the list survives.
