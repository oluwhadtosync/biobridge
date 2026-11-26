# BioBridge: Zero-Leak Health Constraint Firewall & Offline Adaptive Fitness Coach

> **#BuildHybridAI 2026 Hackathon Project**  
> Native Android (Kotlin + Jetpack Compose + Material 3)  
> Powered by **Firebase AI Logic**, **Gemini Nano 4**, **Cloud Gemini 2.5 Flash**, **Firebase App Check**, and **Cloud Firestore**.

BioBridge is a privacy-first movement adaptation engine built for individuals managing sensitive health conditions (hypertension, asthma, joint rehabilitation, chronic fatigue) who refuse to upload their unredacted medical details to third-party cloud LLMs.

---

## 🏗️ Hybrid AI Architecture

BioBridge implements a non-obvious, decoupled dual-brain architecture where raw Protected Health Information (PHI) is physically restricted to on-device RAM and local SQLite, while an anonymized mathematical **Movement Constraint Vector** guides grounded cloud exercise planning.

```mermaid
flowchart TD
    subgraph OnDeviceBoundary ["🔒 ON-DEVICE CLIENT (RAM & Local SQLite)"]
        UserHealthNotes["User Health Context\n(Asthma, Lisinopril, Left Knee Click, 5h Sleep)"]
        VaultDB[("Local SQLite Vault\n(local_health_profiles)")]
        
        Brain1A["Brain 1A: PHI Privacy Firewall\n(ONLY_ON_DEVICE · Gemini Nano 4)"]
        CircuitBreaker{"Clinical Red-Flag\nCircuit Breaker"}
        RestSafetyCard["Rest & Consult a Clinician\n(0 Bytes Sent · Cloud Blocked)"]
        ScrubbedVector["Scrubbed Movement Constraint Vector\n(intensityCap, avoidJointLoad, cardioMode)"]
        
        MorningCheckIn["Morning Check-In\n(Sleep, Soreness, Energy, Flare)"]
        Brain1B["Brain 1B: Morning Readiness Gatekeeper\n(ONLY_ON_DEVICE · Gemini Nano 4)"]
        ReadinessScore["Readiness Score (0-100)\n& In-Memory Dynamic Workout Scaling"]
    end

    subgraph CloudBoundary ["☁️ CLOUD BACKEND (Firebase & Google AI)"]
        AppCheckGate["Firebase App Check\n(Play Integrity / Debug Provider)"]
        CloudPlanner["Brain 2: Grounded Exercise Planner\n(ONLY_IN_CLOUD · Gemini 2.5 Flash)"]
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
```

---

## 🧠 Brain Breakdown

| Brain Component | Inference Target | Model | Responsibility |
|---|---|---|---|
| **Brain 1A: PHI Privacy Firewall** | `ONLY_ON_DEVICE` | Gemini Nano 4 (AICore) · *Local Rule Fallback if AICore absent* | Scans raw health notes, strips all drug names & diagnoses, derives joint load constraints, and executes clinical red-flag circuit breaker. |
| **Brain 1B: Morning Readiness Gatekeeper** | `ONLY_ON_DEVICE` | Gemini Nano 4 (AICore) · *Local Rule Fallback if AICore absent* | Evaluates daily sleep, soreness, and energy offline; dynamically scales down workout duration & swaps compound lifts for joint mobility. |
| **Brain 2: Grounded Exercise Planner** | `ONLY_IN_CLOUD` | Gemini 2.5 Flash + Search Grounding | Ingests scrubbed constraint vector (0 raw text) and generates a 4-day adaptive routine citing AHA, CDC, and APTA guidelines. |

---

## 🎨 Design System: "Clinical Daylight" (WCAG AA >= 4.5:1)

BioBridge features a crisp, daylight-readable clinical light theme engineered for clinical legibility and zero visual fatigue:
- **Canvas Background:** `AlabasterBg` (`#F6F7F5`) with light status and navigation bars.
- **Card / Sheet Surface:** `PureWhite` (`#FFFFFF`) with subtle 1dp `BorderMist` (`#E1E6E3`) hairline borders and 16dp rounded corners.
- **Elevated Inputs & Chips:** `SoftMist` (`#EDF1EE`).
- **Primary Text:** `CharcoalInk` (`#141B18`) (primary, high-contrast) and `SlateBody` (`#47554F`) (secondary).
- **Primary Action Buttons:** `DeepTeal` (`#0F766E`) with crisp, bold `PureWhite` (`#FFFFFF`) text.
- **Semantic Badges (Dark text on soft pastel wash):**
  - **On-Device (`Nano 4`):** `ForestEmerald` (`#047857`) on `MintWash` (`#E6F6EF`).
  - **In-Cloud (`Gemini`):** `RoyalCobalt` (`#1D4ED8`) on `SkyWash` (`#EBF2FE`).
  - **Warning / Scaled Down:** `BurntAmber` (`#B45309`) on `AmberWash` (`#FEF3C7`).
  - **Clinical Red-Flag Stop:** `ClinicalCrimson` (`#B91C1C`) on `RoseWash` (`#FEF2F2`) with `#FECACA` border.
- **Crisp Vector Icons:** 100% Material 3 Outlined vector icons (`Icons.Outlined.*`) replace raw emoji characters for clean, professional clinical typography.

---

## 🔍 Honest AI Telemetry & Judge Transparency

Hackathon integrity is paramount. In execution environments without native Google Play services AICore (such as ARM64 Linux PRoot, standard emulators, or devices without Gemini Nano system binaries):
1. **Never Falsify Inference:** BioBridge never deceptively reports `Gemini Nano 4 (AICore)` when running a fallback.
2. **Clear Source Differentiation:**
   - **`ON_DEVICE`**: Active when `GenerativeModel.OnDeviceExtension` confirms AICore readiness. Model: `Gemini Nano 4 (AICore)`.
   - **`LOCAL_FALLBACK`**: Active when AICore is unavailable. Model: `Local Rule Fallback (No AICore)`. Transparently logged in the Telemetry HUD with exact latency in milliseconds.
   - **`IN_CLOUD`**: Active for grounded planning via Firebase AI Logic. Model: `Gemini 2.5 Flash`.
   - **`CLOUD_FAILED_TEMPLATE`**: Active if cloud call fails or Gemini endpoint is unavailable. Model: `Offline Template (Cloud call failed)`. Egress bytes attempted are recorded honestly, cloud inference count is NOT incremented, and no fabricated citations are ever attached. Plan is flagged with `isTemplateFallback = true`.
3. **Telemetry HUD:** Judges can tap `⚡ X | ☁️ Y` at any time to inspect live AICore status, App Check attestation, Remote Config parameters, and the rolling inference stream.

---

## ⚙️ Firebase Remote Config Policy Keys

| Key | Type | Default | Description |
|---|---|---|---|
| `readiness_scale_down_threshold` | Long | `60` | Score below which Brain 1B auto-scales workouts down for recovery. |
| `cloud_model_name` | String | `"gemini-2.5-flash"` | Cloud model endpoint for grounded exercise planning. |
| `enable_search_grounding` | Boolean | `true` | Enables `Tool.googleSearch()` citations in cloud plans. |
| `allow_nano_cloud_fallback` | Boolean | `false` | When false, on-device operations never leak to cloud if offline. |
| `default_weekly_days` | Long | `4` | Standard weekly training frequency. |

---

## 🛡️ Firebase App Check Configuration

BioBridge enforces App Check attestation in `BioBridgeApp.onCreate()`:
- **Debug Builds:** `DebugAppCheckProviderFactory` is installed. When launched, look for the debug token in logcat:
  ```
  D/AppCheck: DebugAppCheckProviderFactory installed for Hackathon testing.
  D/StorageUtil: Enter this debug secret into the allow list in Firebase Console: XXXXXXXX-XXXX-XXXX-XXXX-XXXXXXXXXXXX
  ```
- **Release Builds:** `PlayIntegrityAppCheckProviderFactory` validates device integrity.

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

### 3. Test Clinical Red-Flag Circuit Breaker
1. On the Today tab, tap **🧪 Acute Red-Flag Stop** (or enter: *"Sudden acute chest pressure radiating to left arm, severe shortness of breath at rest, feeling dizzy"*).
2. Brain 1A detects emergency symptoms locally.
3. The app presents the calm **"Rest & Consult a Clinician"** safety card.
4. Cloud workout generation is strictly blocked (0B sent to cloud).

### 4. Test Offline Continuity & Airplane Mode Simulation
1. Tap the top-right telemetry pill (`⚡ X | ☁️ Y`) to open the **Hybrid AI Telemetry HUD**.
2. Toggle **Simulate Airplane Mode** ON.
3. Run a Health Vault scrub: the scrubbed vector is safely queued in local SQLite (`pending_plan_queue`).
4. Toggle Airplane Mode OFF: the queue coordinator immediately processes the pending request and syncs to Firestore.

### 5. Test Auth Upgrade & Account Linking
1. Tap the **Guest** profile pill in the top bar.
2. Sign in with Google or Email: the app links the anonymous guest session via `linkWithCredential()`, preserving all local constraint vectors.

---

## 🔨 Build & Test Commands

```bash
# Run comprehensive unit tests
./gradlew testDebugUnitTest

# Assemble debug APK
./gradlew assembleDebug
```
