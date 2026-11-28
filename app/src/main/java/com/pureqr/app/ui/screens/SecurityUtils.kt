package com.pureqr.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
//import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.pureqr.app.util.PayloadAnalyzer
import com.pureqr.app.util.Severity

enum class RiskLevel(val label: String, val color: Color) {
    HIGH("HIGH RISK", Color(0xFFE57373)),
    MEDIUM("USE CAUTION", Color(0xFFFFB74D)),
    LOW("LOW RISK", Color(0xFF81C784)),
    INFO("WORTH A LOOK", Color(0xFF64B5F6))
}

data class AnalysisFinding(
    val title: String,
    val description: String,
    val risk: RiskLevel,
    val icon: ImageVector
)

object SecurityUtils {
    /** The checks live in [PayloadAnalyzer] (pure Kotlin, unit tested); this maps them to UI findings. */
    fun analyzePayload(rawValue: String): List<AnalysisFinding> {
        return PayloadAnalyzer.analyze(rawValue).map { finding ->
            when (finding.severity) {
                Severity.HIGH -> AnalysisFinding(finding.title, finding.description, RiskLevel.HIGH, Icons.Default.Warning)
                Severity.MEDIUM -> AnalysisFinding(finding.title, finding.description, RiskLevel.MEDIUM, Icons.Default.Security)
                Severity.INFO -> AnalysisFinding(finding.title, finding.description, RiskLevel.INFO, Icons.Default.Info)
            }
        }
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
            RiskLevel.INFO -> "Nothing dangerous found, but there are details worth a look."
        }
    }
}
