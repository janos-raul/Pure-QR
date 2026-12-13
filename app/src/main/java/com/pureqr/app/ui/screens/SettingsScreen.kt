package com.pureqr.app.ui.screens

//import androidx.compose.foundation.background
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
//import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
//import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pureqr.app.R
import com.pureqr.app.viewmodel.ScanResolution
import com.pureqr.app.viewmodel.SettingsViewModel
import com.pureqr.app.viewmodel.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenLicenses: () -> Unit
) {
    val themeMode by viewModel.themeMode.collectAsState()
    var showThemeDialog by remember { mutableStateOf(false) }
    var showResolutionDialog by remember { mutableStateOf(false) }
    val scanResolution by viewModel.scanResolution.collectAsState()
    var showInspectorInfo by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SettingsSection(title = "Appearance")
            
            SettingsItem(
                icon = Icons.Default.Brightness4,
                title = "Theme",
                subtitle = when (themeMode) {
                    ThemeMode.SYSTEM -> "System Default"
                    ThemeMode.LIGHT -> "Light"
                    ThemeMode.DARK -> "Dark"
                },
                onClick = { showThemeDialog = true }
            )
            // Wallpaper colors exist from Android 12
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val wallpaperColors by viewModel.wallpaperColors.collectAsState()
                SettingsItem(
                    icon = Icons.Default.Palette,
                    title = "Wallpaper colors",
                    subtitle = if (wallpaperColors) "On: the app takes its colors from your wallpaper. Tap for Pure-QR's indigo."
                    else "Off: Pure-QR's own indigo. Tap to take the colors from your wallpaper.",
                    onClick = { viewModel.setWallpaperColors(!wallpaperColors) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection(title = "Scanner")
            SettingsItem(
                icon = Icons.Default.CameraAlt,
                title = "Camera resolution",
                subtitle = "${scanResolution.label}. ${scanResolution.description}",
                onClick = { showResolutionDialog = true }
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection(title = "History")
            SettingsItem(
                icon = Icons.Default.Delete,
                title = "Clear All History",
                subtitle = "Permanently remove all scanned and generated codes from this device.",
                onClick = { showClearHistoryDialog = true },
                isDestructive = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection(title = "Privacy & Security")
            SettingsItem(
                icon = Icons.Default.Shield,
                title = "100% Offline",
                subtitle = "This app works fully offline. No data ever leaves your device."
            )
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Payload Inspector",
                subtitle = "Checks every scan for scams, look-alike links and trackers. Tap to see what it looks for.",
                onClick = { showInspectorInfo = true }
            )
            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "No Tracking",
                subtitle = "No ads, no analytics, no tracking. Your privacy is our priority."
            )

            Spacer(modifier = Modifier.height(24.dp))

            val context = androidx.compose.ui.platform.LocalContext.current
            val versionName = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                    .getOrNull() ?: ""
            }
            SettingsSection(title = "About")
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            // Opens in the default browser as a separate app; Pure-QR makes no network request itself
            val openLink: (String) -> Unit = { url ->
                try {
                    uriHandler.openUri(url)
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, "No browser available", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            SettingsItem(
                icon = Icons.Default.Info,
                title = "${stringResource(R.string.app_name)} v$versionName",
                subtitle = "Privacy-first QR tools with offline branding and security analysis.",
                onClick = { openLink("https://pure-qr.eu") }
            )
            SettingsItem(
                icon = Icons.Default.Policy,
                title = "Privacy Policy",
                subtitle = "How Pure-QR handles your data",
                onClick = { openLink("https://pure-qr.eu/privacy.html") }
            )
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms of Service",
                subtitle = "The rules for using Pure-QR",
                onClick = { openLink("https://pure-qr.eu/terms/") }
            )
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Open source licenses",
                subtitle = "Libraries built into Pure-QR and their licenses",
                onClick = onOpenLicenses
            )
        }
    }

    if (showResolutionDialog) {
        AlertDialog(
            onDismissRequest = { showResolutionDialog = false },
            title = { Text("Camera resolution") },
            text = {
                Column {
                    Text(
                        "How sharp the picture is that the scanner reads. Raise it if small or thin codes will not scan. " +
                            "Choose Standard if the camera feels slow or the phone gets warm. " +
                            "The camera uses the closest size it supports.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    ScanResolution.entries.forEach { option ->
                        ThemeOption(option.label, scanResolution == option) {
                            viewModel.setScanResolution(option)
                            showResolutionDialog = false
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showResolutionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Choose Theme") },
            text = {
                Column {
                    ThemeOption("System Default", themeMode == ThemeMode.SYSTEM) {
                        viewModel.setThemeMode(ThemeMode.SYSTEM)
                        showThemeDialog = false
                    }
                    ThemeOption("Light", themeMode == ThemeMode.LIGHT) {
                        viewModel.setThemeMode(ThemeMode.LIGHT)
                        showThemeDialog = false
                    }
                    ThemeOption("Dark", themeMode == ThemeMode.DARK) {
                        viewModel.setThemeMode(ThemeMode.DARK)
                        showThemeDialog = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showInspectorInfo) {
        InspectorInfoDialog(onDismiss = { showInspectorInfo = false })
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear All History?") },
            text = { Text("This action cannot be undone. All your scanned and generated QR codes will be permanently deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun InspectorInfoDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                    Text(
                        text = "Payload Inspector",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    Text(
                        text = "Before you open or use a code, Pure-QR reads what is inside it and checks it for known tricks. " +
                            "You see exactly what was found, so you decide.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                    InspectorSectionTitle("Risk levels")
                    Spacer(modifier = Modifier.height(8.dp))
                    RiskLevelRow(RiskLevel.LOW.color, "Low risk", "Nothing suspicious was found.")
                    RiskLevelRow(RiskLevel.INFO.color, "Worth a look", "Harmless, but there are details to know about, such as trackers.")
                    RiskLevelRow(RiskLevel.MEDIUM.color, "Use caution", "The code triggers an action or looks unusual. Check before you continue.")
                    RiskLevelRow(RiskLevel.HIGH.color, "High risk", "A known scam or attack technique. Do not open it unless you are sure.")

                    Spacer(modifier = Modifier.height(28.dp))
                    InspectorSectionTitle("What it checks")
                    Spacer(modifier = Modifier.height(16.dp))

                    SecurityInfoItem(
                        icon = Icons.Default.Link,
                        title = "Links",
                        description = "Fake look-alike domains, hidden @ tricks, raw IP addresses, link shorteners, risky domain endings, sites imitating well-known brands, hidden redirects and unencrypted http.",
                        color = RiskLevel.HIGH.color
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    SecurityInfoItem(
                        icon = Icons.Default.BugReport,
                        title = "Files",
                        description = "Apps, installers, archives and macro documents, recognised by their real file type and not by what the link claims.",
                        color = RiskLevel.HIGH.color
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    SecurityInfoItem(
                        icon = Icons.Default.Phone,
                        title = "Calls & texts",
                        description = "Who you would call or text. Phone service codes such as *21*…# and premium short-code numbers are flagged.",
                        color = RiskLevel.MEDIUM.color
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    SecurityInfoItem(
                        icon = Icons.Default.Payments,
                        title = "Payments & accounts",
                        description = "Payment requests (Bitcoin, UPI and others) and two-factor secret keys, which should be treated like passwords.",
                        color = RiskLevel.MEDIUM.color
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    SecurityInfoItem(
                        icon = Icons.Default.Wifi,
                        title = "Wi-Fi",
                        description = "Open networks without a password, outdated WEP security and hidden networks.",
                        color = RiskLevel.MEDIUM.color
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    SecurityInfoItem(
                        icon = Icons.Default.VisibilityOff,
                        title = "Hidden tricks & trackers",
                        description = "Invisible or text-reversing characters used to disguise addresses, and tracking markers such as utm_ and fbclid.",
                        color = RiskLevel.INFO.color
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Text(
                        text = "Everything is checked 100% on your device. The code is never sent anywhere and the checks need no internet. " +
                            "It cannot know whether a website is safe, only what the code itself reveals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Got it")
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun InspectorSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun RiskLevelRow(color: Color, name: String, meaning: String) {
    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(14.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(text = name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = meaning,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SecurityInfoItem(
    icon: ImageVector,
    title: String,
    description: String,
    color: Color
) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            color = color.copy(alpha = 0.1f),
            shape = CircleShape,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = color)
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ThemeOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = null)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun SettingsSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    isDestructive: Boolean = false
) {
    val isClickable = onClick != null
    
    Surface(
        onClick = { onClick?.invoke() },
        enabled = isClickable,
        shape = RoundedCornerShape(16.dp),
        // Tappable items get a clearly visible tint and an outline in their own color, so they stand
        // out from the plain information rows on a light theme too
        color = if (isClickable) {
            if (isDestructive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else Color.Transparent,
        border = if (isClickable) {
            androidx.compose.foundation.BorderStroke(
                1.dp,
                (if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary).copy(alpha = 0.35f)
            )
        } else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isClickable) {
                    if (isDestructive) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                } else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isClickable) {
                        if (isDestructive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    } else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
