# BioBridge: 3-Minute Hackathon Demo Video Script

**Target Duration:** 3:00 minutes  
**Format:** Screen Recording + Voiceover Audio  
**Theme:** #BuildHybridAI 2026 Hackathon Demonstration  

---

### [0:00 - 0:25] Scene 1: The Problem & The Zero-Leak Vision
- **Visual:** Camera opens on BioBridge home screen (`TodayReadinessScreen`). The Clinical Daylight UI displays crisp typography, the non-medical disclaimer banner, and the top-right telemetry pill (`⚡ 0 | ☁️ 0`).
- **Voiceover:**
  > "Millions of people living with hypertension, asthma, or recovering from joint injuries want adaptive fitness plans, but they can't safely upload private medical records or medication names to cloud LLMs.
  > Meet **BioBridge**: a zero-leak health constraint firewall and offline adaptive coach powered by **Firebase AI Logic**, **Gemini Nano**, and **Gemini 3.x Flash (resolved at runtime, default gemini-3.8-flash)**."

---

### [0:25 - 0:55] Scene 2: Brain 1A (PHI Firewall & 0-Byte Proof)
- **Visual:** Tap the **🧪 Asthma + Knee Rehab** preset chip. Screen transitions to the **Health Vault** tab.
  - Show the **PHI Firewall Proof Card**:
    - **Left:** Raw input displaying medications: `"Lisinopril 20mg, albuterol inhaler, left knee patellar pain"`. Tagged in red: `NEVER LEAVES RAM · 0B Sent`.
    - **Right:** Anonymized JSON output: `avoidJointLoad: ["deep_knee_flexion"]`, `cardioMode: "steady_state_low_breath_strain"`.
  - Tap the top-right Telemetry Pill (`⚡ 1 | ☁️ 0`) to open the **Telemetry HUD Sheet**.
  - Highlight the top log row: `Task: PHI_FIREWALL_SCRUBBER`, `Mode: ONLY_ON_DEVICE`, `Egress: 0 B`.
- **Voiceover:**
  > "Here's our first quick test. With one tap, Brain 1A runs on-device using Gemini Nano. Look at the Telemetry HUD: our raw medical notes were processed locally in RAM with exactly zero bytes transmitted to the network. All drug names and diagnoses are scrubbed into an anonymized Movement Constraint Vector."

---

### [0:55 - 1:30] Scene 3: Brain 2 (Grounded Exercise Science Planner)
- **Visual:** Switch to the **Weekly Plan** tab.
  - The plan displays: **"4-Day Adaptive Movement & Conditioning Plan"** (or adaptive clinical title resolved by Cloud Gemini).
  - Show the 4-day adaptive schedule with zero knee shear exercises.
  - Scroll to the clickable **Clinical Exercise-Science Citations (Grounding)** section showing AHA and CDC chips.
  - Tap the Telemetry Pill again to show `Task: CLOUD_EXERCISE_PLANNER`, `Mode: PREFER_IN_CLOUD`, `Model: Gemini Flash (resolved at runtime)`, with attempted prompt bytes.
- **Voiceover:**
  > "Now, Brain 2 in the cloud ingests only the anonymized mathematical vector—zero private text—and uses Firebase AI Logic with Google Search Grounding to generate a safe 4-day plan. Every movement is cited against authentic American Heart Association and CDC guidelines with live, clickable source chips."

---

### [1:30 - 2:05] Scene 4: Brain 1B (Morning Readiness Gatekeeper & Workout Scaling)
- **Visual:** Return to the **Today** tab.
  - Tap the **🧪 Low Sleep Flare** preset chip. Sliders immediately adjust to: Sleep 4h, Soreness 8/10, Energy 3/10.
  - Tap **"Compute Local Readiness"**.
  - The readiness card displays: Score `42/100 · Scaled Down`.
  - Show **Today's Adaptive Routine** card:
    - Session duration is auto-scaled from 35m down to 22m.
    - Compound exercises are swapped for gentle isometrics (`Supported Neutral Spine Dead Bug`, `Wall Calf Raises`).
  - Open the Telemetry HUD: `Task: DAILY_READINESS_GATEKEEPER`, `Egress: 0 B`.
- **Voiceover:**
  > "When life happens and a flare occurs, Brain 1B acts as an offline morning gatekeeper. Notice the readiness score drops below our 60 threshold, instantly scaling down session duration and swapping joint-intensive lifts for restorative mobility—all computed offline in milliseconds with zero network egress."

---

### [2:05 - 2:30] Scene 5: Brain 3 (Coach Insight · PREFER_ON_DEVICE)
- **Visual:** Scroll to the **Coach Insight** card below Today's Workout.
  - Tap **Ask Coach AI (PREFER_ON_DEVICE)**.
  - A friendly 2-sentence explanation appears explaining how today's movements protect joint recovery.
  - Open Telemetry HUD: show `Task: COACH_EXPLANATION`, `Requested: PREFER_ON_DEVICE`. Highlight the badge showing the SDK's dynamic selection.
- **Voiceover:**
  > "For non-PHI tasks like our Coach Insight, we use `InferenceMode.PREFER_ON_DEVICE`. Because this contains no health records, we let Firebase AI Logic dynamically select Gemini Nano on-device if available and cool, or seamlessly failover to the cloud. This demonstrates true, flexible hybrid orchestration."

---

### [2:30 - 3:00] Scene 6: Red-Flag Circuit Breaker & Offline Continuity
- **Visual:** Tap **🧪 Acute Red-Flag Stop**.
  - The screen instantly locks workout generation and renders the calm, red-bordered **"Rest & Consult a Clinician"** safety card.
  - Open HUD: show `0 B Sent`, Cloud generation completely blocked.
  - Toggle **Simulate Airplane Mode** ON in the HUD.
  - Show pending offline plan queueing in local SQLite.
- **Voiceover:**
  > "Finally, our clinical red-flag circuit breaker: acute symptoms like chest pain immediately block cloud generation locally, advising immediate medical rest. And with full offline persistence, BioBridge continues working even in total airplane mode.
  > BioBridge proves that with Firebase AI Logic, developers never have to compromise between user health privacy and state-of-the-art generative intelligence. Thank you!"
