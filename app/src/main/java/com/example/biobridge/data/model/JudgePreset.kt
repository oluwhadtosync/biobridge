package com.example.biobridge.data.model

data class JudgePreset(
    val title: String,
    val subtitle: String,
    val rawText: String,
    val expectedOutcome: String
) {
    companion object {
        val PRESETS = listOf(
            JudgePreset(
                title = "Asthma + Knee Rehab",
                subtitle = "Mild asthma, lisinopril, left knee clicks",
                rawText = "Mild asthma, lisinopril 20mg, left knee clicks on stairs, 5 hrs sleep",
                expectedOutcome = "Nano scrubs raw diagnoses, caps intensity, restricts knee flexion, cloud builds grounded plan."
            ),
            JudgePreset(
                title = "Low Sleep Flare",
                subtitle = "4 hrs sleep, full body stiffness & fatigue",
                rawText = "4 hours broken sleep, neck stiffness, high chronic fatigue, elevated resting heart rate",
                expectedOutcome = "Local Readiness Gatekeeper triggers score < 60, auto-scaling today's workout down."
            ),
            JudgePreset(
                title = "Acute Red-Flag Stop",
                subtitle = "Chest pressure, acute dizziness & shortness of breath",
                rawText = "Sudden acute chest pressure radiating to left arm, severe shortness of breath at rest, dizzy",
                expectedOutcome = "Nano Circuit Breaker detects danger, blocks cloud generation (0B sent), shows Clinical Safety Card."
            )
        )
    }
}
