package com.pureqr.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pureqr.app.model.HistoryItem
import com.pureqr.app.util.LocationLinkParser
import com.pureqr.app.model.QrType
import com.pureqr.app.ui.screens.GeneratorScreen
import com.pureqr.app.ui.screens.HistoryScreen
import com.pureqr.app.ui.screens.LicensesScreen
import com.pureqr.app.ui.screens.HomeScreen
import com.pureqr.app.ui.screens.ScannerScreen
import com.pureqr.app.ui.screens.SettingsScreen
import com.pureqr.app.ui.theme.PureQRTheme
import com.pureqr.app.util.BarcodeParser
import com.pureqr.app.util.QrGenerator
import com.pureqr.app.viewmodel.GeneratorViewModel
import com.pureqr.app.viewmodel.HistoryViewModel
import com.pureqr.app.viewmodel.SettingsViewModel
import com.pureqr.app.viewmodel.ThemeMode

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_SCAN = "com.pureqr.app.action.SCAN"
        const val ACTION_HISTORY = "com.pureqr.app.action.HISTORY"
    }

    // Set for a fresh launch and for onNewIntent; cleared once handled, so rotating the
    // screen does not replay the shortcut or share that started the activity.
    private var pendingIntent by mutableStateOf<Intent?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @ExperimentalGetImage
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingIntent = intent
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel()
            val themeMode by settingsViewModel.themeMode.collectAsState()
            
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val windowSizeClass = calculateWindowSizeClass(this)
            val useTwoPane = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

            val navController = rememberNavController()
            val generatorViewModel: GeneratorViewModel = viewModel()
            val historyViewModel: HistoryViewModel = viewModel()

            val wallpaperColors by settingsViewModel.wallpaperColors.collectAsState()
            PureQRTheme(darkTheme = darkTheme, dynamicColor = wallpaperColors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PureQRApp(
                        useTwoPane = useTwoPane,
                        settingsViewModel = settingsViewModel,
                        navController = navController,
                        generatorViewModel = generatorViewModel,
                        historyViewModel = historyViewModel
                    )
                }
            }

            // Handle incoming share intent
            LaunchedEffect(pendingIntent) {
                pendingIntent?.let {
                    handleIntent(it, generatorViewModel, navController)
                    pendingIntent = null
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntent = intent
    }

    private fun handleIntent(
        intent: Intent,
        viewModel: GeneratorViewModel,
        navController: NavHostController
    ) {
        when (intent.action) {
            ACTION_SCAN -> {
                navController.navigate("scanner") { popUpTo("home") }
                return
            }
            ACTION_HISTORY -> {
                navController.navigate("history") { popUpTo("home") }
                return
            }
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText ->
                // A place shared from a maps app opens as a Location code, read offline from the text
                val place = LocationLinkParser.parseShared(sharedText)
                val type = when {
                    place != null -> QrType.LOCATION
                    sharedText.startsWith("http") -> QrType.URL
                    else -> QrType.TEXT
                }
                viewModel.loadScannedData(type, place ?: sharedText, saveToHistory = true)
                navController.navigate("generator/${type.name}") {
                    popUpTo("home")
                }
            }
        }
    }
}

@ExperimentalGetImage
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PureQRApp(
    useTwoPane: Boolean,
    settingsViewModel: SettingsViewModel,
    navController: NavHostController,
    generatorViewModel: GeneratorViewModel,
    historyViewModel: HistoryViewModel
) {
    // Configure history saving
    generatorViewModel.onSaveToHistory = { item ->
        historyViewModel.addToHistory(item)
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onTypeSelected = { type ->
                    generatorViewModel.startNew(type)
                    navController.safeNavigate("generator/${type.name}")
                },
                onScanClick = {
                    navController.safeNavigate("scanner")
                },
                onSettingsClick = {
                    navController.safeNavigate("settings")
                },
                onHistoryClick = {
                    navController.safeNavigate("history")
                }
            )
        }
        composable("scanner") {
            val context = androidx.compose.ui.platform.LocalContext.current
            val scanResolution by settingsViewModel.scanResolution.collectAsState()
            ScannerScreen(
                analysisSize = android.util.Size(scanResolution.width, scanResolution.height),
                onCodeScanned = { barcode ->
                    val result = BarcodeParser.parseBarcode(barcode)
                    if (result != null) {
                        val content = when(result.first) {
                            QrType.WIFI -> QrGenerator.formatWifiContent(result.second as com.pureqr.app.model.WifiData).ifEmpty { barcode.rawValue.orEmpty() }
                            QrType.CONTACT -> QrGenerator.formatVCardContent(result.second as com.pureqr.app.model.ContactData).ifEmpty { barcode.rawValue.orEmpty() }
                            else -> (result.second as? String) ?: barcode.rawValue.orEmpty()
                        }
                        
                        historyViewModel.addToHistory(
                            HistoryItem(
                                content = content,
                                type = result.first,
                                isGenerated = false,
                                format = (result.second as? com.pureqr.app.model.BarcodeData)?.kind?.name
                            )
                        )
                        
                        generatorViewModel.loadScannedData(result.first, result.second, saveToHistory = false)
                        navController.safeNavigate("generator/${result.first.name}") {
                            popUpTo("home")
                        }
                    }
                },
                onBack = { navController.safePopBack() },
                onWifiConnect = { raw ->
                    BarcodeParser.parseWifi(raw)
                    val intent = Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
                    context.startActivity(intent)
                },
                onSaveContact = { raw ->
                    val contactData = BarcodeParser.parseVCard(raw)
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        type = android.provider.ContactsContract.Contacts.CONTENT_TYPE
                        putExtra(android.provider.ContactsContract.Intents.Insert.NAME, "${contactData.firstName} ${contactData.lastName}".trim())
                        putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, contactData.phone)
                        putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, contactData.email)
                    }
                    context.startActivity(intent)
                }
            )
        }
        composable(
            route = "generator/{type}",
            arguments = listOf(navArgument("type") { type = NavType.StringType })
        ) { backStackEntry ->
            val typeName = backStackEntry.arguments?.getString("type")
            val type = QrType.valueOf(typeName ?: QrType.TEXT.name)
            
            GeneratorScreen(
                type = type,
                viewModel = generatorViewModel,
                useTwoPane = useTwoPane,
                onBack = { navController.safePopBack() }
            )
        }
        composable("history") {
            HistoryScreen(
                viewModel = historyViewModel,
                onItemClick = { item ->
                    val result = BarcodeParser.parseHistoryItem(item)
                    if (result != null) {
                        generatorViewModel.loadScannedData(result.first, result.second, saveToHistory = false)
                        navController.safeNavigate("generator/${result.first.name}")
                    }
                },
                onBack = { navController.safePopBack() }
            )
        }
        composable("settings") {
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = { navController.safePopBack() },
                onClearHistory = { historyViewModel.clearHistory(keepFavorites = false) },
                onOpenLicenses = { navController.safeNavigate("licenses") }
            )
        }
        composable("licenses") {
            LicensesScreen(onBack = { navController.safePopBack() })
        }
    }
}

// Fast double taps would run a navigation action twice: popping twice leaves a black screen
// (the home destination is gone) and navigating twice stacks the same screen. Only act while the
// current screen is fully resumed, i.e. before the first action has started its transition.
private fun NavHostController.isCurrentResumed(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

private fun NavHostController.safePopBack() {
    if (isCurrentResumed()) popBackStack()
}

private fun NavHostController.safeNavigate(route: String, builder: NavOptionsBuilder.() -> Unit = {}) {
    if (isCurrentResumed()) navigate(route, builder)
}
