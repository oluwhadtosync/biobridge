# BioBridge v1.0.0-preview (#BuildHybridAI Hackathon Release)

### 🚀 Zero-Leak Health Constraint Firewall & Offline Adaptive Fitness Coach
Built with **Firebase AI Logic**, **Gemini Nano**, and **Gemini 3.x Flash (resolved at runtime, default gemini-3.8-flash)**.

---

### 📦 Assets Included
- **`app-debug.apk`**: Pre-built debug APK ready for installation on any ARM64 / x86_64 Android device (Android 8.0+ / API 26+).
- **Target Package Name:** `com.example.biobridge.preview`

---

### 📲 Quick Installation via ADB
```bash
# Install APK directly to connected device
adb install -r app-debug.apk
```

---

### 🛡️ App Check Notes for Hackathon Judges
- **Zero-Setup Cloud & On-Device Verification (Monitoring Mode):**
  App Check is integrated (Play Integrity for release, Debug provider for testing). For judging, enforcement is in monitoring mode so the APK works with zero setup; the backend is protected by per-user rate limits and a budget cap, and enforcement will be enabled after judging.
- **On-Device Inference (Brain 1A, Brain 1B, Red-Flag Circuit Breaker):**
  Functions 100% offline directly on device silicon or via local rule fallback. **Requires ZERO App Check setup and zero network connection.**
- **Build with your own Firebase project (optional enforcement):**
  If compiling from source with your own Firebase project and you choose to enable enforcement, inspect logcat for the debug secret generated on device (`adb logcat -s StorageUtil`) and add that UUID under **Firebase Console > App Check > Apps > `com.example.biobridge.preview` > Debug tokens** (or set `FIREBASE_APPCHECK_DEBUG_SECRET` in `local.properties`).

---

### ✨ Highlights & New Features in this Build
1. **On-Device Model Lifecycle Management:**
   - Active status monitoring (`DOWNLOADABLE` -> `DOWNLOADING (%)` -> `AVAILABLE`).
   - Automatic download trigger on compatible Pixel 8/9 and Galaxy S24 hardware.
   - Real-time download progress bar in Today screen banner and Telemetry HUD.
   - "Retry / Download Gemini Nano" button in the Telemetry HUD.
2. **Flexible Hybrid Orchestration & Dual-Brain Routing:**
   - **Brain 1B (Morning Readiness):** Switched to `PREFER_ON_DEVICE` with local pre-scrubbing of user flare notes (0B egress on local fallback).
   - **Brain 2 (Weekly Plan):** Uses `PREFER_IN_CLOUD`. If offline or cloud calls fail while Gemini Nano is available, it gracefully generates an ungrounded on-device draft (`isOnDeviceDraft = true`) badged "On-device draft · will be re-grounded online" and queues for online re-grounding.
   - **Brain 3 (Coach Insight):** Automatically runs after check-in and plan adaptation (`PREFER_ON_DEVICE`).
3. **Dynamic Cloud Model Resolution:**
   - Ordered candidate list (`gemini-3.8-flash`, `gemini-3.6-flash`, `gemini-3.5-flash`, `gemini-flash-latest`) pinged at startup/diagnostics, caching the first successful endpoint for the session and skipping 404/not found errors.
4. **100% Honest Telemetry:**
   - Telemetry HUD accurately records `ON_DEVICE`, `IN_CLOUD`, `LOCAL_FALLBACK`, and `CLOUD_FAILED_TEMPLATE`.
   - Never attaches fabricated AHA/CDC citations when offline or when cloud calls fail.
   - Shows exact latency (ms) and egress byte count (0B for all PHI tasks).
5. **4-Day Adaptive Routine Harmonization:**
   - Unified 4-day training schedule aligned with Remote Config defaults.
6. **Universal Build Support:**
   - Clean, standard Gradle 8.14.3 wrapper.
   - No machine-specific paths or hardcoded developer secrets.
   - Proguard keep rules included for release verification.
