# jimvro for Android

Native, local-first gym diary built with Kotlin and Jetpack Compose.

## Features

- Today dashboard for training, nutrition, and latest weigh-in
- Configurable breakfast, lunch, and dinner protein reminders with daily progress
- Workout logging with exercises, sets, reps, weight, RPE, and volume
- Offline form checks with a skeleton overlay, rep count, angle range and optional spoken cues
- Monthly workout calendar, live personal records, and rep-range progression suggestions
- Body measurements with history
- Device-locked progress-photo timeline and comparison
- Manual food and macro logging
- On-device barcode scanning with Open Food Facts product lookup
- Optional meal-photo macro estimates via your own Gemini API key
- Room/SQLite storage with no account or Jimvro server
- Light and dark themes following device settings

Diary entries are stored on device. Barcode recognition happens
on device; fetching a product that is not already cached requires internet.
Scanned products and photo estimates are reviewed before they are saved.
Photo estimates require an optional Gemini API key you enter in Settings;
the meal photo is then sent to Google Gemini for that request only.

## During a workout

- **Equipment busy?** suggests alternatives for the same muscle group. Search
  or filter by equipment, then choose **Swap for today**. Only unlogged sets
  move. Rep targets stay in place. Starting weights come from the replacement
  exercise's history and stay blank when no matching load exists. Your saved
  template and completed sets stay intact.
- **Machine setup** saves a note per exercise, such as seat height, pin number
  and grip. Tap the note to edit or clear it. Notes are stored on device and
  included in database backups.
- **Ghost workout** compares working sets with the previous session for that
  exercise. Tap to expand the comparison. Rep and volume changes count only
  matched, logged sets. Volume appears when both sides have weights for all
  matched sets. Warm-ups and extra sets don't affect the comparison.

## Form check

During an active workout, tap **Form check** on a supported squat, push-up or
biceps curl. Position the phone for a side view with one person visible. Keep
the full body in frame for squats and push-ups. For curls, keep one shoulder,
elbow, wrist and hip in view and move both arms together.

Tap **Start form check**. The bundled [MediaPipe Pose Landmarker Lite](https://developers.google.com/edge/mediapipe/solutions/vision/pose_landmarker)
model runs on device without a key, network connection or session time limit.
The tracker measures projected knee or elbow angles on one side. It counts
a cycle after observing extension, flexion and a return to extension. Missing
joints, an oblique view, fast movement and partial reps can affect estimates.
Cues describe sustained changes in alignment and cannot establish safety.
Tap **Enable voice cues** to hear reminders through an installed offline English Android voice.

Tap **Finish check** for a temporary summary. Leaving the app ends tracking.
No reps are written to the workout automatically. **Review with Gemini** is
optional and uses the same API key as meal estimates to send aggregate
measurements. No camera frames or pose coordinates are sent.

## Requirements

- Android Studio with JDK 17 or newer
- Android SDK 36
- Android device or emulator running Android 8.0 (API 26) or newer

## Build

Open this directory in Android Studio, allow Gradle sync to finish, then run the
`app` configuration. From terminal:

```sh
./gradlew testDebugUnitTest assembleDebug
```

Debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Architecture

- `ui/` — Compose navigation, screens, dialogs, and design system
- `data/` — Room entities/DAOs, repository, and Open Food Facts client
- `domain/` — reusable business rules such as macro scaling
- `AppViewModel` — lifecycle-aware UI state and write operations

Room schema exports live in `app/schemas/` and should be committed with future
database migrations.

## Privacy

See the full [Privacy Policy](PRIVACY.md).

Android cloud backup is disabled. App requests internet access for product
lookup, optional Gemini photo estimates and set reviews, Google Play services
barcode scanner delivery and MediaPipe usage and performance metrics.
Any Gemini API key you enter is stored only in local app preferences.

Product data is provided by [Open Food Facts](https://world.openfoodfacts.org/).
Photo estimates and optional set reviews use [Google Gemini](https://ai.google.dev/) with your own key.

### Pose model

Source: [Google MediaPipe pose_landmarker_lite, float16, version 1](https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task).
SHA-256: `59929e1d1ee95287735ddd833b19cf4ac46d29bc7afddbbf6753c459690d574a`.
MediaPipe Tasks Vision 1.2.3 supports the app's Android 8 minimum.
