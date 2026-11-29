package com.pureqr.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pureqr.app.R

private data class Component(val name: String, val license: String)

// Keep in sync with the "Third-party components" list in NOTICE
private val components = listOf(
    Component("AndroidX libraries (Jetpack Compose, CameraX, Navigation, DataStore, Lifecycle, Activity, Core)", "Apache License 2.0"),
    Component("Material Components for Android", "Apache License 2.0"),
    Component("Material Icons by Google", "Apache License 2.0"),
    Component("ZXing (\"Zebra Crossing\") core", "Apache License 2.0"),
    Component("Google ML Kit Barcode Scanning", "ML Kit Terms of Service")
)

private const val ML_KIT_TERMS = "https://developers.google.com/ml-kit/terms"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    // Read from the app's own resources: works fully offline
    val apacheText = remember {
        runCatching {
            context.resources.openRawResource(R.raw.license_apache_2_0).bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Open source licenses") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        SelectionContainer {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Heading("Pure-QR")
                Body(
                    "Copyright (C) 2026 Janos Raul Szabo. Pure-QR is free software under the GNU General Public " +
                        "License, version 3 or later. The source code is at https://github.com/janos-raul/pure-qr"
                )
                Spacer(Modifier.height(8.dp))
                Body(
                    "\u201cFree\u201d here means freedom, not price: anyone may build, study and change the source. " +
                        "The official build with updates, the one on Google Play, is a paid app."
                )
                Spacer(Modifier.height(8.dp))
                Body(
                    "Additional permission under GNU GPL version 3 section 7: if you modify this program by linking " +
                        "or combining it with Google ML Kit or Google Play services, the licensors of this program " +
                        "grant you additional permission to convey the resulting work."
                )

                Heading("Components built into the app")
                components.forEach {
                    Text(it.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(it.license, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(10.dp))
                }
                TextButton(onClick = {
                    // Opens in the browser as a separate app; Pure-QR makes no network request itself
                    try {
                        uriHandler.openUri(ML_KIT_TERMS)
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(context, "No browser available", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) { Text("ML Kit Terms of Service") }

                Heading("Apache License 2.0")
                Text(
                    apacheText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Spacer(Modifier.height(20.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium)
