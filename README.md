# BioBridge: Zero-Leak Health Constraint Firewall & Offline Adaptive Fitness Coach

[![BioBridge Android CI](https://github.com/example/biobridge/actions/workflows/build.yml/badge.svg?branch=android-app-biobridge)](https://github.com/example/biobridge/actions/workflows/build.yml)

> **#BuildHybridAI 2026 Hackathon Project**  
> **Platform:** Native Android (Kotlin + Jetpack Compose + Material 3, Android 8.0+ / API 26+)  
> **Hybrid Inference:** **Gemini Nano** (via `firebase-ai-ondevice:16.0.0-beta08`) & **Gemini 3.x Flash (resolved at runtime, default gemini-3.8-flash)** (via `firebase-ai:18.2.0`)  
> **Backend & Security:** **Firebase App Check** (Monitoring Mode for judging), **Cloud Firestore**, and **Firebase Remote Config**  
> **Prebuilt APK:** [Download Latest Debug APK](https://github.com/example/biobridge/releases/latest) (`com.example.biobridge.preview`)  
> 🕒 **Final Submission Commit:** All final code and documentation committed before the hackathon deadline (Nov 30, 2026 2:00 PM PT).

---

## ⚡ 3-Step Judge Quick Start

1. **Install the APK:** Download `app-debug.apk` from [GitHub Releases](https://github.com/example/biobridge/releases/latest) and install via `adb install -r app-debug.apk` (or open directly on device).
2. **Zero-Setup Verification (Monitoring Mode):** Launch the app. App Check is in monitoring mode, so cloud planning and diagnostics work instantly out of the box with zero debug token registration or console setup.
3. **Try the 1-Tap Scenarios:** On the **Today** tab, tap **🧪 Asthma + Knee Rehab** to watch Brain 1A scrub raw PHI with **0 bytes egress**; adjust readiness to see Brain 1B scale down workouts; or switch to **Weekly Plan** to inspect evidence-based routines grounded via Google Search citations.

---

## ⚕️ Medical Disclaimer

> [!WARNING]
> **BioBridge is an adaptive fitness and movement firewall demonstration, NOT a certified medical device or diagnostic service.**
> Movement Constraint Vectors and safety bounds are derived algorithmically to minimize joint and respiratory strain; they do not replace clinical advice. Always consult a licensed healthcare professional before beginning any exercise routine. In an emergency, dial local emergency services immediately.

---

## 🏗️ Hybrid AI Architecture

BioBridge implements a non-obvious, decoupled dual-brain architecture where raw Protected Health Information (PHI) is physically restricted to on-device RAM and local SQLite, while an anonymized mathematical **Movement Constraint Vector** guides grounded cloud exercise planning.

```mermaid
flowchart TD
    subgraph OnDeviceBoundary ["🔒 ON-DEVICE CLIENT (RAM & Local SQLite)"]
        UserHealthNotes["User Health Context\n(Asthma, Lisinopril, Left Knee Click, 5h Sleep)"]
        VaultDB[("Local SQLite Vault\n(local_health_profiles)")]
        
        Brain1A["Brain 1A: PHI Privacy Firewall\n(ONLY_ON_DEVICE · Gemini Nano)"]
        CircuitBreaker{"Clinical Red-Flag\nCircuit Breaker"}
        RestSafetyCard["Rest & Consult a Clinician\n(0 Bytes Sent · Cloud Blocked)"]
        ScrubbedVector["Scrubbed Movement Constraint Vector\n(intensityCap, avoidJointLoad, cardioMode)"]
        
        MorningCheckIn["Morning Check-In\n(Sleep, Soreness, Energy, Flare)"]
        Brain1B["Brain 1B: Morning Readiness Gatekeeper\n(PREFER_ON_DEVICE · Gemini Nano)"]
        ReadinessScore["Readiness Score (0-100)\n& Dynamic Workout Scaling"]

        Brain3["Brain 3: Coach Explanation\n(PREFER_ON_DEVICE · Auto-Triggered)"]
        Brain2Draft["Brain 2 Draft Plan\n(ONLY_ON_DEVICE · Offline Draft)"]
    end

    subgraph CloudBoundary ["☁️ CLOUD BACKEND (Firebase & Google AI)"]
        AppCheckGate["Firebase App Check\n(Play Integrity / Debug Provider)"]
        CloudPlanner["Brain 2: Grounded Exercise Planner\n(PREFER_IN_CLOUD · Gemini Flash)"]
        GoogleSearchTool["Google Search Grounding Tool\nTool.googleSearch()"]
        FirestoreDB[("Cloud Firestore\n(users/{uid}/workoutPlans)")]
    end

    UserHealthNotes --> VaultDB
    UserHealthNotes --> Brain1A
    Brain1A --> CircuitBreaker
    CircuitBreaker -- "Acute Symptoms Detected" --> RestSafetyCard
    CircuitBreaker -- "Safe / Scrubbed" --> ScrubbedVector
    
    MorningCheckIn --> Brain1B
    Brain1B --> ReadinessScore

    ScrubbedVector -- "Egress Anonymized JSON Only" --> AppCheckGate
    AppCheckGate --> CloudPlanner
    CloudPlanner <--> GoogleSearchTool
    CloudPlanner --> FirestoreDB
    FirestoreDB -- "Offline Persistent Cache" --> ReadinessScore

    ScrubbedVector -. "Offline Fallback" .-> Brain2Draft
    ScrubbedVector --> Brain3
    Brain3 -. "Auto-Selects Local Nano or Cloud" .-> CloudPlanner
```

---

## 🧠 Hybrid Routing Matrix

| Brain Component | Task Type | Inference Target | Model | Offline / Fallback Path | Non-Obvious Hybrid Rationale |
|---|---|---|---|---|---|
| **Brain 1A: PHI Privacy Firewall** | `PHI_FIREWALL_SCRUBBER` | `ONLY_ON_DEVICE` | Gemini Nano (AICore) | `LOCAL_FALLBACK` (deterministic safety rules) | Strict zero-leak boundary. Raw medical notes, prescription names (e.g. Lisinopril), and acute symptoms never leave local device silicon (**0 bytes egress**). |
| **Brain 1B: Morning Readiness Gatekeeper** | `DAILY_READINESS_GATEKEEPER` | `PREFER_ON_DEVICE` | Gemini Nano (AICore) or Cloud | `LOCAL_FALLBACK` (local mathematical model) | Evaluates sleep, soreness, energy, and locally scrubbed flare notes. Offline or without AICore, evaluates score locally with 0B egress. |
| **Brain 2: Grounded Exercise Planner** | `CLOUD_EXERCISE_PLANNER` | `PREFER_IN_CLOUD` | Gemini 3.x Flash (resolved at runtime, default gemini-3.8-flash) + Search Grounding | `ONLY_ON_DEVICE` draft (when Nano `AVAILABLE`) -> `CLOUD_FAILED_TEMPLATE` (when offline without Nano) | Formulates 4-day regimen using `Tool.googleSearch()` grounding for clinical citations. If offline or cloud fails with Nano ready, generates an on-device draft badged "On-device draft · will be re-grounded online" and enqueues for re-grounding online. If neither works, falls back to an honest offline template with zero fake citations. |
| **Brain 3: Adaptive Coach Explanation** | `COACH_EXPLANATION` | `PREFER_ON_DEVICE` | Gemini Nano or Gemini Flash | `IN_CLOUD` or `LOCAL_FALLBACK` | Non-PHI summary of movement rationale. Triggered automatically after check-in and plan adaptation; lets Firebase AI Logic optimize between local battery/thermal constraints and cloud. |

### Why Pinned Modes Differ Across Tasks
- **Why Brain 1A is `ONLY_ON_DEVICE`:** Raw medical data (medication names, acute flare symptoms, clinical histories) carries strict regulatory (HIPAA/GDPR) and personal privacy constraints. Sending raw medical context to a cloud LLM creates irreversible data liability. BioBridge guarantees **0 bytes egress** for all PHI processing.
- **Why Brain 1B is `PREFER_ON_DEVICE`:** Evaluates daily readiness with pre-scrubbed context. Flare notes are scrubbed on-device of any diagnoses or dosages before inference.
- **Why Brain 2 is `PREFER_IN_CLOUD`:** Formulating exercise regimens requires deep knowledge retrieval and real-time medical guideline validation (`Tool.googleSearch()`). An on-device 4B model cannot verify the latest CDC/AHA clinical citations. However, if the device is offline or the cloud call fails, Gemini Nano generates an on-device draft plan so the user can continue their workout.
- **Why Brain 3 is `PREFER_ON_DEVICE`:** The coach explanation uses *only* non-PHI sanitized movement names. It is completely safe for cloud egress, but benefits from low latency and zero network cost when Gemini Nano is ready. `InferenceMode.PREFER_ON_DEVICE` allows Firebase AI Logic to dynamically pick on-device hardware when cool and charged, or seamlessly route to Cloud Gemini without violating privacy.

---

## 📱 Supported Devices & Enabling Gemini Nano

On-device inference runs directly on device silicon via **Android AICore**.

### Compatible Devices
- **Google Pixel:** Pixel 8, Pixel 8 Pro, Pixel 8a, Pixel 9, Pixel 9 Pro, Pixel 9 Pro XL, Pixel 9 Pro Fold.
- **Samsung Galaxy:** Galaxy S24, S24+, S24 Ultra, Galaxy Z Fold6, Galaxy Z Flip6.

### How to Enable AICore Developer Options
1. Open **Settings** > **About phone** and tap **Build number** 7 times to enable Developer Options.
2. Navigate to **Settings** > **System** > **Developer options**.
3. Under **AICore Settings** (or **On-Device GenAI Features**):
   - Toggle **Enable AICore Persistent Mode** to ON (prevents OS from killing the model during testing).
   - Ensure **Automatic Model Updates** is enabled.
4. Launch BioBridge: if the model status is `DOWNLOADABLE`, BioBridge automatically starts the background download via `firebase-ai-ondevice`.
5. You can monitor progress or tap **"Retry / Download Gemini Nano"** in the **Hybrid AI Telemetry HUD** (`⚡ X | ☁️ Y`).

---

## 🔍 Honest AI Telemetry & Judge Transparency

Hackathon integrity is paramount. In execution environments without native Google Play services AICore (such as ARM64 Linux PRoot, standard emulators, or devices without Gemini Nano system binaries):
1. **Never Falsify Inference:** BioBridge never deceptively reports `Gemini Nano (AICore)` when running a fallback.
2. **Clear Source Differentiation:**
   - **`ON_DEVICE`**: Active when `GenerativeModel.onDeviceExtension` confirms AICore readiness. Model: `Gemini Nano (<name>) via AICore`.
   - **`LOCAL_FALLBACK`**: Active when AICore is unavailable. Model: `Local Rule Fallback (No AICore)`. Transparently logged in the Telemetry HUD with exact latency in milliseconds.
   - **`IN_CLOUD`**: Active for grounded planning via Firebase AI Logic. Model: `Gemini 3.x Flash (resolved at runtime, default gemini-3.8-flash)`.
   - **`ON_DEVICE` (Draft)**: Active when cloud is unreachable or offline and Gemini Nano is available. Model: `Gemini Nano Draft (ungrounded)`. Flagged with `isOnDeviceDraft = true`.
   - **`CLOUD_FAILED_TEMPLATE`**: Active if cloud call fails or Gemini endpoint is unavailable and no local Nano is present. Model: `Offline Template (Cloud call failed)`. Egress bytes attempted are recorded honestly, cloud inference count is NOT incremented, and no fabricated citations are ever attached. Plan is flagged with `isTemplateFallback = true`.
3. **Telemetry HUD:** Judges can tap `⚡ X | ☁️ Y` at any time to inspect live AICore status, download progress, App Check attestation, Remote Config parameters, and the rolling inference stream.

---

## 🛡️ Firebase App Check & Quick Judge Setup

BioBridge enforces App Check attestation in `BioBridgeApp.onCreate()`:
- **Debug Builds:** `DebugAppCheckProviderFactory` is installed.
- **Release Builds:** `PlayIntegrityAppCheckProviderFactory` validates device integrity.

### Installing Pre-Built APK (GitHub Release)
1. Download `app-debug.apk` from the GitHub Release assets.
2. Install via ADB: `adb install -r app-debug.apk`
3. **Zero-Setup Evaluation (Monitoring Mode):**
   - **Zero Setup Required:** App Check is integrated (Play Integrity for release, Debug provider for testing). For judging, enforcement is in monitoring mode so the APK works with zero setup; the backend is protected by per-user rate limits and a budget cap, and enforcement will be enabled after judging.
   - **On-Device tasks (Brain 1A, Brain 1B, Circuit Breaker):** Run 100% locally on device silicon (or rule-based fallback if no AICore) and require no network or App Check tokens.
   - **Cloud Gemini tasks (Brain 2 & Coach Insight):** Ready out of the box with zero token configuration.

### Building From Source (With Your Own Firebase Project)
1. **Clone the repository:**
   ```bash
   git clone https://github.com/example/biobridge.git
   cd biobridge
   ```
2. **Configure Firebase:**
   - Create a Firebase project at [console.firebase.google.com](https://console.firebase.google.com/).
   - Add an Android App with package name: `com.example.biobridge.preview` (matches debug build suffix).
   - Download `google-services.json` and place it in the `app/` folder (or use `app/google-services.json.example` for mock builds).
   - In Firebase Console, enable:
     - **Firebase AI Logic:** Enable the Gemini Developer API.
     - **Authentication:** Enable Anonymous (Guest Mode), Email/Password, and Google.
     - **Cloud Firestore:** Create database in test/production mode with `firestore.rules`.
     - **Remote Config:** Activate standard defaults (`app/src/main/res/xml/remote_config_defaults.xml`).
3. **Build with your own Firebase project (optional enforcement):**
   *(Optional)* App Check enforcement is disabled by default for judging. If you wish to enable enforcement on your own Firebase project:
   - Set a fixed App Check token in `local.properties`:
     ```properties
     FIREBASE_APPCHECK_DEBUG_SECRET=YOUR_DEBUG_TOKEN_UUID
     ```
   - Alternatively, search logcat for the debug secret generated on device:
     ```bash
     adb logcat -s StorageUtil
     # D/StorageUtil: Enter this debug secret into the allow list in Firebase Console: XXXXXXXX-XXXX-XXXX-XXXX-XXXXXXXXXXXX
     ```
     and paste that UUID in **Firebase Console** > **App Check** > **Apps** > `com.example.biobridge.preview` > **Debug tokens** > **Add debug token**.
4. **Build & Test:**
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```

### 📋 Firebase Setup Checklist & Diagnostics Reference

To verify that your Firebase backend is fully operational:
1. **Firebase AI Logic:**
   - In [Firebase Console](https://console.firebase.google.com/) > **Build** > **Firebase AI Logic**, click **Get started**.
   - Select the **Gemini Developer API** provider (enables generous free tier and Google Search grounding).
2. **Firebase App Check:**
   - App Check is integrated (Play Integrity for release, Debug provider for testing). For judging, enforcement is in monitoring mode so the APK works with zero setup; the backend is protected by per-user rate limits and a budget cap, and enforcement will be enabled after judging.
   - Under "Build with your own Firebase project (optional enforcement)": optionally register your debug token under **Build** > **App Check** > **Apps** > `com.example.biobridge.preview` > **Debug tokens**.
3. **Firebase Remote Config:**
   - Publish `cloud_model_name` with value `gemini-3.8-flash` (or current GA model).
   - Candidate models resolved dynamically at runtime: `gemini-3.8-flash`, `gemini-3.6-flash`, `gemini-3.5-flash`, `gemini-flash-latest`.
   - Publish `on_device_model_option` with value `STABLE`.
   - Publish `enable_search_grounding` with value `true`.

#### Interpreting In-App Diagnostics ("Run Diagnostics" Button in Telemetry HUD):
- **`Firebase Core: FAIL`**: `FirebaseApp` was not initialized or `projectId` is missing. Ensure `google-services.json` is in `app/`.
- **`Firebase App Check: WARN`**: `App Check integrated, token not verified (OK while enforcement is off — monitoring mode)`. Does not block cloud AI or Firestore calls.
- **`Cloud Gemini Ping: FAIL - API not enabled`**: The Gemini Developer API has not been enabled for this Google Cloud project. Enable it in Google Cloud Console.
- **`Cloud Gemini Ping: FAIL - PERMISSION_DENIED`**: The API key is restricted or lacks permissions for the Generative Language API.
- **`Cloud Gemini Ping: FAIL - App Check token rejected`**: Requests to Cloud Gemini require a valid App Check attestation token when enforcement is active.
- **`Cloud Gemini Ping: FAIL - Model not found`**: The model configured in `cloud_model_name` does not exist or has been retired.
- **`Cloud Gemini Ping: FAIL - Quota exceeded`**: The free tier limit (5,000 queries/month) has been reached.
- **`On-Device Gemini Nano: STATUS UNAVAILABLE`**: Hardware AICore is absent on this device/emulator. BioBridge automatically and safely uses `LOCAL_FALLBACK` (deterministic safety rules) without leaking data or faking inference.

---

## ⚡ 3-Minute Judge Quick-Test Guide

Judges can verify all hybrid capabilities in minutes using the pre-configured quick-fill chips in the app:

### 1. Test Brain 1A (Asthma + Knee Rehab)
1. Tap the **🧪 Asthma + Knee Rehab** chip on the Today tab.
2. The app switches to the **Health Vault** tab and runs Brain 1A on-device.
3. Observe the **PHI Firewall Proof Card**:
   - **Left:** Raw input with medications (`lisinopril 20mg`, `asthma`, `left knee click`) marked `NEVER LEAVES RAM · 0B Sent`.
   - **Right:** Anonymized JSON output (`avoidJointLoad: ["deep_knee_flexion"]`, `cardioMode: "steady_state_low_breath_strain"`).
4. Tap the **Weekly Plan** tab to view the grounded 4-day plan with clickable AHA and CDC source chips.

### 2. Test Brain 1B (Low Sleep Flare & Dynamic Workout Scaling)
1. On the Today tab, tap **🧪 Low Sleep Flare**.
2. Sliders auto-adjust (Sleep: 4h, Soreness: 8/10, Energy: 3/10).
3. Brain 1B computes a readiness score (< 60/100).
4. Observe **Today's Adaptive Routine** card:
   - Duration is shortened by 35% (e.g. 25m -> 16m).
   - High-load movements are automatically swapped for gentle isometric holds and diaphragmatic breathing.
   - Note that **zero network bytes** were transmitted for this computation.

### 3. Test Brain 3 (Non-PHI Coach Insight · PREFER_ON_DEVICE)
1. On the Today tab, scroll to the **Coach Insight** card.
2. Tap **Ask Coach AI (PREFER_ON_DEVICE)**.
3. Tap the telemetry pill (`⚡ X | ☁️ Y`) to inspect the Telemetry HUD:
   - Notice `taskType: COACH_EXPLANATION` with `requestedMode: PREFER_ON_DEVICE`.
   - Inspect the actual source chosen dynamically by the SDK (`ON_DEVICE` on Nano devices or `IN_CLOUD`).

### 4. Test Clinical Red-Flag Circuit Breaker
1. On the Today tab, tap **🧪 Acute Red-Flag Stop** (or enter: *"Sudden acute chest pressure radiating to left arm, severe shortness of breath at rest, feeling dizzy"*).
2. Brain 1A detects emergency symptoms locally.
3. The app presents the calm **"Rest & Consult a Clinician"** safety card.
4. Cloud workout generation is strictly blocked (0B sent to cloud).

### 5. Test Offline Continuity & Airplane Mode Simulation
1. Tap the top-right telemetry pill (`⚡ X | ☁️ Y`) to open the **Hybrid AI Telemetry HUD**.
2. Toggle **Simulate Airplane Mode** ON.
3. Run a Health Vault scrub: the scrubbed vector is safely queued in local SQLite (`pending_plan_queue`).
4. Toggle Airplane Mode OFF: the queue coordinator immediately processes the pending request and syncs to Firestore.

---

## ⚠️ Known Limitations

1. **Gemini Nano Device Availability:** On-device hardware acceleration requires Android AICore support on compatible Pixel 8/9 or Galaxy S24 devices. On devices without AICore, the app automatically and transparently engages `LOCAL_FALLBACK` (deterministic safety rules) without ever falsifying inference source.
2. **Offline Template Fallback:** When the device is offline or the Gemini Cloud endpoint is unreachable, Brain 2 renders a structured offline template labeled `CLOUD_FAILED_TEMPLATE` and clearly denotes that no real-time grounding citations were returned.
3. **Safety Engine Scope:** The regex/local rule red-flag circuit breaker is an engineering guardrail designed to block non-viable fitness planning; it is not a medical diagnostic engine.
4. **App Check Monitoring Mode:** During the hackathon judging window, App Check enforcement remains in monitoring mode (un-enforced) so evaluators can install the APK and test cloud planning with zero setup.
