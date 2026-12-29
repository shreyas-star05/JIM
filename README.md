# JIM

A gym tracker for Android that pulls in everything your Galaxy Watch 6 measures. Offline, no account, no ads.

## Install

1. On your phone, open the [latest release](../../releases/latest) and download **JIM.apk**.
2. Open it and tap **Install**. The first time, Android asks you to allow your browser or Files app to install unknown apps.
3. Updates install the same way, right over the old version. Every release is signed with the same key, so your workouts stay.

## Connect your Galaxy Watch 6

Your watch syncs to Samsung Health, Samsung Health shares with Health Connect, and JIM reads Health Connect.

1. In **Samsung Health**: menu → **Settings** → **Health Connect** → allow everything.
2. In **JIM**: Watch tab → **Connect** → allow everything.
3. **Rest timer on your wrist:** in the **Galaxy Wearable** app → Watch settings → Notifications, make sure JIM is on. The "Rest over" alert then buzzes your watch.

**Heart rate on every set:** start a **Weights** workout on the watch when you begin and stop it when you finish. JIM matches it to your workout and takes the heart rate and calories from it. All-day heart rate works too, but Samsung Health sends it in batches, so it can show up later. Open Samsung Health on the phone to push it through, then tap refresh on the workout.

## What it does

- **Plan:** routines with sets, rep range and rest; a weekly schedule. Starts with a 5-day split (Chest, Back, Legs, Shoulders, Arms on Mon–Fri). Push/Pull/Legs, Upper/Lower and Full Body are one tap away.
- **Workout:** last session's numbers next to every set, a suggestion for each exercise (double progression: hit the top of the rep range on every set, then add the smallest plate), warm-up/drop/failure sets, rest timer in the notification shade, PR badges, plate calculator.
- **See form:** a 3D demo for 100 of the 101 built-in exercises, in your plan, while you add an exercise and during a workout. Turn it, slow it down, look at one muscle, and compare 2–3 common mistakes with the right form. It's all inside the app, so it works without internet.
- **From the watch:** heart rate per set and per workout, zones, calories, watch-recorded workouts (walks, runs…), steps, sleep with stages, overnight low heart rate, blood oxygen, VO2 max, weight, body fat, BMR, BMI.
- **Progress:** estimated 1-rep max over time for every exercise, weekly sets per muscle, workouts per week against your goal, streaks, a training calendar.
- **Your data:** stored only on the phone. Back up to a JSON file, restore it, or export every set as CSV.

Not available: stress, energy score and skin temperature. Samsung Health doesn't share those with other apps.

## 3D demos

The movements, the player and the body come from [talktofit-3d-exercises](https://github.com/cihataykas/talktofit-3d-exercises) by Mustafa Cihat Aykaş, and the gym machines from [gym3d](https://github.com/devteamdrew/gym3d) by devteamdrew, both under the MIT licence. `tools/forms.py` says which demo each exercise uses and copies the files.

## Building

Plain Gradle: `./gradlew :core:test :app:assembleRelease`. Every push to `main` builds and tests on GitHub Actions; commits with `[release]` in the message publish a release with the APK. `core/` is the gym logic in plain Kotlin with unit tests; `app/` is the Jetpack Compose UI, Health Connect and the workout service. The emulator job taps through every screen and saves screenshots to the `ci-results-emulator` branch.
