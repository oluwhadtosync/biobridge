# BioBridge: Zero-Leak Health Constraint Firewall & Offline Adaptive Fitness Coach

### #BuildHybridAI 2026 Hackathon Submission

---

### 💡 Inspiration
Over 60% of adults manage at least one chronic health condition—such as hypertension, exercise-induced asthma, patellofemoral knee pain, or chronic fatigue. For these individuals, generic one-size-fits-all workout routines are dangerous. High-intensity intervals can spike hypertensive blood pressure, deep knee squats aggravate joint cartilage, and unpaced cardio can trigger asthma attacks.

While modern LLMs can synthesize adaptive exercise regimens, people are rightfully terrified of uploading unredacted medical notes, medication lists (e.g. Lisinopril, Albuterol), and acute symptom flares to public cloud AI endpoints.

We asked: **What if we could physically decouple private medical data from exercise science planning using true Hybrid AI?**

BioBridge was built to solve this dilemma: an on-device privacy firewall running Gemini Nano strips and sanitizes sensitive health records entirely in RAM, producing an anonymized mathematical **Movement Constraint Vector**. Only this anonymized constraint vector is sent to Cloud Gemini 3.x Flash (resolved at runtime, default `gemini-3.8-flash`) with Google Search Grounding to formulate evidence-based routines, ensuring zero medical data ever leaves the phone.

---

### 🚀 What It Does
BioBridge is a native Android application that bridges private clinical constraints with grounded fitness science:
1. **Brain 1A (PHI Privacy Firewall · `ONLY_ON_DEVICE`):** Scans raw health notes, redacts all medication names and diagnoses, extracts mechanical joint load constraints (`avoidJointLoad: ["deep_knee_flexion"]`, `cardioMode: "steady_state_low_breath_strain"`), and executes an immediate local red-flag circuit breaker if cardiac/respiratory emergencies are detected.
2. **Brain 1B (Morning Readiness Gatekeeper · `PREFER_ON_DEVICE`):** Computes daily readiness (0–100) based on sleep duration, muscle soreness, energy, and locally scrubbed flare notes. If a flare is detected (score < 60), it dynamically scales down today's workout duration by 35% and swaps compound lifts for joint mobility and diaphragmatic breathing—transmitting **0 network bytes** when processed locally.
3. **Brain 2 (Grounded Exercise Planner · `PREFER_IN_CLOUD`):** Ingests the anonymized constraint vector and prompts Gemini Flash with `Tool.googleSearch()` grounding to assemble a 4-day adaptive routine citing real American Heart Association (AHA) and CDC physical activity guidelines. If offline or cloud calls fail while Gemini Nano is available, Brain 2 gracefully generates an ungrounded on-device draft badged "On-device draft · will be re-grounded online".
4. **Brain 3 (Coach Explanation · `PREFER_ON_DEVICE`):** A non-PHI feature that summarizes today's routine into a friendly 2-sentence explanation, automatically triggered after check-in and plan adaptation. Using `InferenceMode.PREFER_ON_DEVICE`, it allows the Firebase AI Logic SDK to dynamically execute on-device when Gemini Nano is ready or smoothly route to cloud without user friction.
5. **Offline Queue & Resilient Continuity:** If Airplane Mode is engaged, scrubbed constraint requests are queued in local SQLite (`pending_plan_queue`) and synced automatically to Cloud Firestore upon reconnection.

---

### 🧠 How We Used Firebase AI Logic & Hybrid Architecture
BioBridge is built from the ground up around the official **Firebase AI Logic** and **Firebase AI On-Device** SDKs (`com.google.firebase:firebase-ai:18.2.0` and `com.google.firebase:firebase-ai-ondevice:16.0.0-beta08`):

- **`ONLY_ON_DEVICE` (AICore / Gemini Nano):**
  Used for Brain 1A. Enforces strict cryptographic and physical isolation of Protected Health Information (PHI). We leverage `GenerativeModel.onDeviceExtension` to monitor real-time AICore readiness, initiate background model downloads when `DOWNLOADABLE`, and expose progress (`DOWNLOADING %`) directly in the UI.
- **`PREFER_IN_CLOUD` (Cloud Gemini 3.x Flash + Search Grounding with On-Device Draft Fallback):**
  Used for Brain 2. Leverages `Tool.googleSearch()` to pull verified clinical exercise standards. Candidate cloud models are resolved dynamically at runtime (`gemini-3.8-flash`, `gemini-3.6-flash`, etc.). If offline or cloud fails with Nano ready, an ungrounded on-device draft plan is created locally.
- **`PREFER_ON_DEVICE` (Dynamic Hybrid Allocation):**
  Used for Brain 1B (Morning Readiness) and Brain 3 (Coach Insights). Flare notes are pre-scrubbed on-device, and movement explanations contain zero PHI, giving Firebase AI Logic full autonomy to select the best execution target based on device temperature, battery, and AICore availability.
- **Firebase App Check:**
  App Check is integrated (Play Integrity for release, Debug provider for testing). For judging, enforcement is in monitoring mode so the APK works with zero setup; the backend is protected by per-user rate limits and a budget cap, and enforcement will be enabled after judging.
- **Cloud Firestore & Firebase Remote Config:**
  Firestore maintains an offline persistent cache for workout plans and anonymized vectors. Remote Config dynamically pushes clinical thresholds (`readiness_scale_down_threshold: 60`, `default_weekly_days: 4`, `cloud_model_name: "gemini-3.8-flash"`).

---

### 🛠️ How We Built It
- **Language & UI:** 100% Kotlin with Jetpack Compose and Material 3, styled with a high-contrast **"Clinical Daylight"** light design system (WCAG AA >= 4.5:1).
- **Architecture:** Unidirectional Data Flow (UDF) with Clean Architecture, ViewModels, Kotlin StateFlow, and Coroutines.
- **Local Persistence:** Android SQLite database for local health profiles and pending offline queues.
- **Telemetry System:** Real-time **Hybrid AI Telemetry HUD** recording prompt snippets, attempted egress bytes, actual inference sources, model names, and exact execution latencies in milliseconds.

---

### ⚡ Value Proposition
BioBridge delivers **guaranteed zero-leak health privacy without sacrificing cutting-edge generative AI capabilities**. By running constraint extraction locally on Gemini Nano and reserving cloud Gemini exclusively for anonymized mathematical vectors, users with serious health conditions can safely benefit from adaptive, science-backed fitness coaching without ever compromising their medical privacy.

---

### 🧗 Challenges We Overcame
1. **Handling Real-World Gemini Nano Lifecycles:** AICore is not always pre-loaded. We implemented active status listening (`DOWNLOADABLE` -> `DOWNLOADING (%)` -> `AVAILABLE`) with automated download initiation and an honest deterministic fallback rule engine that never fakes model names or inference sources.
2. **Strict Egress Quarantine:** Ensuring that zero raw clinical words (e.g. drug brand names, diagnostic codes) escape to the cloud. We implemented unit-tested security assertions (`assertStrictlyScrubbed`) that intercept and fail any outbound payload containing raw medical terms.
3. **App Check Multi-Environment Portability:** Making sure hackathon judges can build from source, run automated CI workflows, and inspect debug APKs without getting blocked by App Check attestation gates. Enforcement is kept in monitoring mode for judging so the app works seamlessly with zero setup.

---

### 🏆 Accomplishments We're Proud Of
- **100% Honest Telemetry:** Every single inference call is transparently labeled in the HUD (`ON_DEVICE`, `IN_CLOUD`, `LOCAL_FALLBACK`, or `CLOUD_FAILED_TEMPLATE`).
- **Verifiable Zero-Byte Egress:** Complete proof in the Telemetry HUD that Brain 1A and Brain 1B transmit exactly 0 bytes over the network.
- **Smooth Airplane Mode Resilience:** Offline queuing in SQLite with automatic background synchronization upon network reconnection.
- **Comprehensive Test Suite:** 13 unit tests covering PII scrubber boundaries, scaling policies, red-flag circuit breakers, and honest cloud failure handling.

---

### 🔮 What's Next for BioBridge
- **Wear OS Companion App:** Real-time heart rate monitoring during workouts to automatically pause exercise if heart rate exceeds the constraint vector cap.
- **Health Connect Integration:** Direct on-device sync with Google Health Connect for sleep, resting heart rate, and step count.
- **Clinician Companion Portal:** A secure web dashboard where physical therapists and cardiologists can review patients' anonymized movement constraint trends.
