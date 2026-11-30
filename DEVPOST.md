# BioBridge — Devpost Submission Write-up (#BuildHybridAI 2026)

Copy each section into the matching field of the Devpost form.

---

## General info

**Project name** (≤ 60 chars)
`BioBridge`

> Your screenshot shows the name "Earbridge". It is probably a typo. Change it to **BioBridge** so it matches the app, the repo and the video.

**Elevator pitch** (≤ 200 chars)
```
Private adaptive fitness coach: Gemini Nano scrubs health notes on-device, and only an anonymous movement vector goes to Cloud Gemini via Firebase AI Logic to build a safe weekly plan.
```
(about 185 characters)

---

## About the project (paste into the Markdown box)

```markdown
## Inspiration
People with asthma, knee injuries, heart conditions or chronic pain are told to "exercise safely", but a generic fitness app does not know their limits. To personalise a plan, most apps ask users to upload exactly the information they should keep private: diagnoses, medication names and flare-up symptoms. We wanted a coach that adapts to a person's body without that data ever leaving the phone.

## What it does
BioBridge is an Android adaptive-fitness coach with a "zero-leak" design:

- **Brain 1A, Privacy Firewall (on-device only).** The user types free-text health notes, for example "lisinopril 20mg, asthma, left knee clicks on stairs". Gemini Nano on the phone turns them into an anonymous **Movement Constraint Vector**: joints to avoid loading, intensity cap, cardio mode and session length. The raw text never leaves the device (0 bytes sent).
- **Brain 1B, Morning Readiness Gatekeeper (prefer on-device).** Sleep, soreness and energy sliders produce a readiness score. A low score automatically shortens the session and swaps high-load moves for gentle ones.
- **Brain 2, Weekly Planner (prefer cloud).** Only the anonymous vector is sent to Cloud Gemini through Firebase AI Logic, which returns a 4-day joint-safe plan as structured JSON. If the device is offline or the cloud call fails and Nano is available, an on-device draft is generated. The plan can be expanded, collapsed and deleted (with confirmation).
- **Brain 3, Coach Explanation (prefer on-device).** A short, non-sensitive explanation of why today's routine changed.
- **Clinical red-flag circuit breaker.** Emergency phrases such as chest pressure or severe breathlessness stop all planning locally and show a "Rest & consult a clinician" card. Nothing is sent to the cloud.
- **Honest telemetry.** A HUD shows, for every call, whether it really ran on-device, in the cloud or on local rules, with the real latency, bytes sent and model name. It also shows the real error when something fails. No synthetic or fake plans are ever shown.

## How we built it
- **Kotlin + Jetpack Compose** (Material 3), MVVM with coroutines and Flow.
- **Firebase AI Logic (hybrid inference)**, the core of the app:
  - `Firebase.ai(backend = GenerativeBackend.googleAI())`, with no Gemini API key and no direct REST calls in the code.
  - On-device: `OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE)` for the privacy firewall, and `PREFER_ON_DEVICE` for readiness and coaching, via `firebase-ai-ondevice` (Gemini Nano through AICore).
  - Cloud: `PREFER_IN_CLOUD` for planning, with `responseMimeType = "application/json"`. The model is resolved once at startup and cached.
- **Firebase App Check** (Play Integrity for release, debug provider for testing).
- **Firebase Remote Config** for the cloud model name, the readiness threshold and the on-device model option.
- **Cloud Firestore** with least-privilege rules, so each user can only read and write their own data.
- **Firebase Authentication** (guest sign-in, upgradable to email or Google).
- Local SQLite vault and a pending-plan queue, so planning requests made offline sync when the connection returns.
- Unit tests cover the routing matrix, the PHI scrubber boundary, the red-flag circuit breaker, readiness scaling, honest cloud/error labelling and auth-collision handling.

## Challenges we ran into
- **Keeping PHI strictly on-device.** We added a strict payload check that rejects any cloud request containing a medication name or diagnosis keyword.
- **Quota errors.** Our first version used the Google Search tool and probed several models in a burst, which hit quota limits. We removed the search tool, resolve the model once and cache it, and moved the project to a pay-as-you-go tier with much higher rate limits.
- **Honesty in the UI.** Early builds showed a fallback "template" plan when the cloud failed, which was misleading. We removed it entirely. The app now shows the real error with a Retry button.
- **Small-screen layout.** The header, badges and pills had to fit and not clip on narrow phones.

## Accomplishments that we're proud of
- A real hybrid architecture where each task is routed to on-device or cloud for a reason (privacy, latency, capability), not for show.
- 0 bytes of raw health text leave the phone, and the app proves it in its own telemetry.
- Telemetry labels are always truthful about what actually ran.
- A clinical safety circuit breaker that works offline.

## What we learned
- Firebase AI Logic's hybrid modes (`ONLY_ON_DEVICE`, `PREFER_ON_DEVICE`, `PREFER_IN_CLOUD`) map cleanly onto privacy tiers.
- Rate limits and billing tiers are product concerns, not only infrastructure ones.
- Showing the real failure state builds more trust than a polished fake result.

## What's next
Wearable readiness inputs, multilingual coaching, clinician-shareable exports, and enforcing App Check after judging.

*BioBridge is a fitness-planning aid, not a medical diagnostic tool.*
```

---

## Built with (tags)

```
Kotlin, Jetpack Compose, Android, Firebase AI Logic, Gemini Nano, Gemini API, Firebase App Check, Firebase Remote Config, Cloud Firestore, Firebase Authentication, AICore, SQLite, Kotlin Coroutines, kotlinx.serialization, Material 3, Gradle
```

## "Try it out" links
1. **GitHub repo:** `https://github.com/<your-username>/biobridge` (push the `android-app-biobridge` branch, make the repo **public**, and use this URL)
2. **Test APK:** link to the debug APK `app/build/outputs/apk/debug/app-debug.apk`. Upload it to a GitHub Release or Google Drive with "anyone with the link" access.
3. **Demo video (YouTube):** add the link after you upload.

---

## Additional info (judges only)

| Field | What to enter |
|---|---|
| Submitter type | Individual (or Team, if there are several contributors) |
| Country of residence | Your real country. Check the rules for excluded jurisdictions. |
| Organization name | Leave blank, or enter your organization if you have one |
| Project start date (MM-DD-YY) | `11-27-26` (date of the first commit) |
| New or existing before Nov 11, 2026? | **New**. The first commit is dated Nov 27, 2026. |
| If it existed before, explain | Not applicable. If the form insists: "Built entirely during the submission period (first commit 27 Nov 2026)." |
| Platform(s) | **Android** |

### Explain how your project meets the main technology requirement
```
BioBridge uses Firebase AI Logic's hybrid inference on Android, as the core of the app.

- Firebase.ai(backend = GenerativeBackend.googleAI()) is the only AI entry point. There is no Gemini API key and no direct REST call anywhere in the code.
- On-device: OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE) runs Gemini Nano (via firebase-ai-ondevice / AICore) for the PHI privacy firewall. PREFER_ON_DEVICE is used for the readiness gatekeeper and the coach explanation.
- Cloud: PREFER_IN_CLOUD sends only an anonymous Movement Constraint Vector to Cloud Gemini through Firebase AI Logic to generate the 4-day plan as structured JSON. If cloud fails and Nano is available, an on-device draft is produced.
- Firebase App Check is integrated (Play Integrity for release, debug provider for testing). Remote Config, Cloud Firestore and Firebase Auth are also used.
- Telemetry shows, per call, whether it ran on-device or in the cloud, with the real model, latency and bytes sent.
Code: HybridBioBridgeRouter.kt, OnDevicePrivacyFirewallService.kt, MorningReadinessGatekeeperService.kt, CloudExercisePlannerService.kt.
```

### Demo / hosted app URL
Link to the APK download (see "Try it out" above).

### Testing instructions or credentials
```
No account or credentials are needed. The app opens with automatic guest sign-in.

1. Install the APK (Android 8+). Gemini Nano needs a supported AICore device (Pixel 8+ or Galaxy S24+). On other phones the on-device steps use deterministic local rules and are labelled LOCAL_FALLBACK. The cloud plan still works.
2. Today tab -> tap "Asthma + Knee Rehab". The app switches to Health Vault and shows the raw notes next to the anonymous JSON, with 0 bytes sent.
3. Weekly Plan tab -> a 4-day plan generated through Firebase AI Logic. Tap the title to expand or collapse it. Use the trash icon to delete it (with confirmation).
4. Today tab -> tap "Low Sleep Flare". The readiness score drops and the routine is shortened.
5. Today tab -> tap "Acute Red-Flag Stop". Planning is blocked locally and a "Rest & consult a clinician" card appears.
6. Tap the top-right pill (lightning/cloud counters) to open the Telemetry HUD. It shows the real source, model, latency and error for every call. "Run Diagnostics" checks the Firebase setup.
Optional: toggle "Simulate Airplane Mode" in the HUD to see offline queueing and sync.
```

### Open-source license URL
`https://github.com/<your-username>/biobridge/blob/android-app-biobridge/LICENSE`
The repo already contains an Apache License 2.0 file ([LICENSE](file:///root/android-apps/biobridge/LICENSE)). It must be visible in the repo's About section, so after pushing, make sure GitHub shows "Apache-2.0" there.

---

## 3-minute demo video outline (YouTube, English)
| Time | Show |
|---|---|
| 0:00–0:20 | The problem: health apps ask for private data. BioBridge's promise: zero leak. |
| 0:20–1:00 | Asthma + Knee Rehab preset: raw notes, anonymous vector, "0 B sent". |
| 1:00–1:40 | Weekly Plan from Firebase AI Logic: expand, collapse, delete with confirmation. |
| 1:40–2:10 | Low Sleep Flare: readiness score drops and the session shrinks. |
| 2:10–2:30 | Red-flag stop card. |
| 2:30–3:00 | Telemetry HUD (on-device vs cloud counters), code snippet of `Firebase.ai(...)` and the architecture. |

## Pre-submission checklist
- [ ] Project name fixed to **BioBridge**
- [ ] Repo public, branch pushed, Apache-2.0 visible in About
- [ ] No `local.properties`, keys or `google-services.json` secrets committed (check history)
- [ ] APK uploaded and link tested
- [ ] YouTube video ≤ 3:00 with English audio or subtitles, set to public
- [ ] Submit before **Nov 30, 2026, 2:00 PM PT**
