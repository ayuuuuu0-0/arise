# Arise

**Arise (`com.arise.app`)** is a local-first, dark-RPG Android personal transformation OS combining progressive-overload training, a calorie-deficit Indian PG nutrition engine, Duolingo-style unified streak mechanics, a native 60–120 FPS sculpted anatomical exercise animation engine, 5 Life Reset–inspired home-screen widgets, Samsung Health Connect sync, and an optional Gemini 2.5 Flash + Remote MCP Personal Coaching Bridge.

## Core Modules

- **Anti-Rush Strength & Progressive Overload Engine (`Mon / Wed / Thu`)**
  - Monday: Back, Room Pull-Up Bar Progression & Core (zero benches needed during Monday chest rush)
  - Wednesday: Open-Bench Chest, Shoulders & Core
  - Thursday: Dedicated Leg Day (Squat, Single-Leg Glute Bridge, Calves & Wall Tibialis Raise)
  - Real-time 3D OpenGL ES 3.0 anatomical exercise engine (`ExerciseMotionCanvas.kt` + `app.talktofit.exerciseplayer`) for all 16 exercises — realistic sculpted 3D male body & gym equipment rendered live on GPU with Blaze-Orange muscle activation, 360° orbit, pinch-zoom, `0.5x` slow-mo, and Good Form vs Common Mistake comparison
  - Mid-session sets persisted immediately to SQLite (`active_workout_sets`) with non-destructive Room migrations (`v1 → v5`)
- **Calorie-Deficit Indian PG Nutrition Engine**
  - Smart `USE PG` / `TRIM PG` / `SKIP PG · SWAP` filtering around a real weekly PG menu
  - Automatic Tuesday & Saturday vegetarian rules + office lunch pairing + weekly shopping list
- **Unified Duolingo-Style Streak Engine & Exact Local Alarms**
  - 7-day flame strip, earned Streak Shields (1 per 7 lit days, max 2), XP multipliers (`1.0x → 2.0x`), Lifetime Level that never decreases
  - 6 smart on-device `AlarmManager` notifications (morning launch, smart hydration with `+250ml/+500ml` actions, escalating evening streak rescue auto-silenced once lit)
- **5 Android Home-Screen Widgets**
  - **Character 2×2**, **Character & Streak 4×2**, **66-Day Journey 4×2**, **Interactive Daily Quests 4×3**, and **Interactive Water Tracker 4×2** (`+250 ml`, `+500 ml`, undo directly from home screen)
- **Non-Gym Running & Samsung Health Connect**
  - Official `androidx.health.connect:connect-client` integration for Distance, Duration, Pace & Heart Rate from Samsung Health + full manual logger with calf safety warnings
- **Privacy-First Architecture**
  - Local Room SQLite storage (`arise_v1.db`), zero ads/analytics SDKs, private abstinence & health records locked on-device by default
  - Optional Node.js + MCP Personal Coaching Bridge (`/backend`) ready for Railway Free deployment

## Repository Structure

```text
android/   # Native Kotlin + Jetpack Compose Android app (package: com.arise.app)
backend/   # Optional Node 22+ Personal Coaching Bridge + Remote MCP Server (10 narrow tools)
```

## Build Android APK

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

## Open-Source 3D Exercise Attribution

- Real-time 3D OpenGL ES exercise player, body rig, muscle shaders, and exercise motion clips: [cihataykas/talktofit-3d-exercises](https://github.com/cihataykas/talktofit-3d-exercises) (MIT License, see `assets/exercises3d/TALKTOFIT-LICENSE.txt`).
- 3D gym machine and equipment meshes: [devteamdrew/gym3d](https://github.com/devteamdrew/gym3d) (MIT License, see `assets/exercises3d/equipment/gym3d-LICENSE.txt`).
