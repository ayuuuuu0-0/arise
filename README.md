# Arise

**Arise (`com.arise.app`)** is a local-first, dark-RPG Android personal transformation OS combining progressive-overload training, a calorie-deficit Indian PG nutrition engine, Duolingo-style streak mechanics, animated offline exercise GIFs, Android home-screen widgets, Samsung Health Connect sync, and an optional Gemini 2.5 Flash + Remote MCP Personal Coaching Bridge.

## Core Modules

- **Anti-Rush Strength & Progressive Overload Engine (`Mon / Wed / Fri`)**
  - Monday: Legs, Back / Room Pull-Up Bar Progression & Lower-Leg Armor (zero benches needed during Monday chest rush)
  - Wednesday: Chest, Shoulders & Core (open benches mid-week)
  - Friday: Athletic Split Legs, Pull-Up Mastery & Calves
  - 16 bundled offline looping exercise form GIFs (`assets/exercise_gifs/`)
  - Mid-session sets persisted immediately to SQLite (`active_workout_sets`) with non-destructive Room migrations (`v1 → v5`)
- **Calorie-Deficit Indian PG Nutrition Engine**
  - Smart `USE PG` / `TRIM PG` / `SKIP PG · SWAP` filtering around a real weekly PG menu
  - Automatic Tuesday & Saturday vegetarian rules + office lunch pairing + weekly shopping list
- **Duolingo-Style Streak Engine & Exact Local Alarms**
  - 7-day flame strip, earned Streak Shields (1 per 7 lit days, max 2), XP multipliers (`1.0x → 2.0x`), Lifetime Level that never decreases
  - 6 smart on-device `AlarmManager` notifications (morning launch, smart hydration with `+250ml/+500ml` actions, escalating evening streak rescue auto-silenced once lit)
- **Android Home-Screen Widgets**
  - **Arise Water Tracker Widget** (`+250 ml`, `+500 ml`, undo directly from home screen)
  - **Arise Streak Flame Widget** (evolving anime avatar, live streak count, multiplier & shield status)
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

## Open-Source Media Credits

- 3D anatomical bodyweight exercise animations (`720×450`): [RomashkaHEHE/workout-motion-gifs](https://github.com/RomashkaHEHE/workout-motion-gifs) (CC0 Public Domain).
- 3D gym equipment exercise animations: [myunusyesil/gym-exercise-animations](https://github.com/myunusyesil/gym-exercise-animations) (MIT / CC BY 4.0).
