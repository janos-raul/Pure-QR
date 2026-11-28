package com.pureqr.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
//import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class RiskLevel(val label: String, val color: Color) {
    HIGH("HIGH RISK", Color(0xFFE57373)),
    MEDIUM("MODERATE RISK", Color(0xFFFFB74D)),
    LOW("LOW RISK", Color(0xFF81C784)),
    INFO("INFO", Color(0xFF64B5F6))
}

data class AnalysisFinding(
    val title: String,
    val description: String,
    val risk: RiskLevel,
    val icon: ImageVector
)

object SecurityUtils {
    fun analyzePayload(rawValue: String): List<AnalysisFinding> {
        val findings = mutableListOf<AnalysisFinding>()
        
        // Executables
        if (rawValue.contains(".apk", ignoreCase = true)) {
            findings.add(AnalysisFinding("Executable File", "Links to an Android app package (.apk). Use extreme caution.", RiskLevel.HIGH, Icons.Default.Warning))
        }
        if (rawValue.contains(".exe", ignoreCase = true) || rawValue.contains(".zip", ignoreCase = true)) {
            findings.add(AnalysisFinding("Potentially Malicious File", "Contains references to executable or compressed files.", RiskLevel.HIGH, Icons.Default.Warning))
        }
        
        // Intents & Actions
        if (rawValue.startsWith("SMSTO:", ignoreCase = true)) {
            val parts = rawValue.split(":")
            val recipient = parts.getOrNull(1) ?: "Unknown"
            findings.add(AnalysisFinding("SMS Action", "Triggers an SMS to $recipient. Verify message body before sending.", RiskLevel.MEDIUM, Icons.Default.Security))
        }
        if (rawValue.startsWith("tel:", ignoreCase = true)) {
            findings.add(AnalysisFinding("Phone Call Action", "Triggers a phone call. May lead to unauthorized charges.", RiskLevel.MEDIUM, Icons.Default.Security))
        }
        if (rawValue.startsWith("intent:", ignoreCase = true)) {
            findings.add(AnalysisFinding("System Intent", "Attempts to trigger a deep-link action in a specific app.", RiskLevel.MEDIUM, Icons.Default.Security))
        }
        
        // Privacy / Tracking
        val trackers = listOf("utm_", "ref", "fbclid", "gclid", "click_id", "uid", "affiliate_id")
        val foundTrackers = trackers.filter { rawValue.contains(it, ignoreCase = true) }
        if (foundTrackers.isNotEmpty()) {
            findings.add(AnalysisFinding("Tracking Detected", "Contains markers used to track your behavior (${foundTrackers.joinToString(", ")}).", RiskLevel.INFO, Icons.Default.Info))
        }
        
        return findings
    }

    fun calculateRisk(rawValue: String): RiskLevel {
        val findings = analyzePayload(rawValue)
        return when {
            findings.any { it.risk == RiskLevel.HIGH } -> RiskLevel.HIGH
            findings.any { it.risk == RiskLevel.MEDIUM } -> RiskLevel.MEDIUM
            findings.any { it.risk == RiskLevel.INFO } -> RiskLevel.INFO
            else -> RiskLevel.LOW
        }
    }

    fun getRiskDescription(risk: RiskLevel): String {
        return when(risk) {
            RiskLevel.HIGH -> "Critical security threat detected in the payload."
            RiskLevel.MEDIUM -> "Action-based payload detected. Verify before proceeding."
            RiskLevel.LOW -> "Standard payload. No immediate threats detected."
            RiskLevel.INFO -> "Content is safe but contains privacy trackers."
        }
    }
}
