package com.pureqr.app.ui.screens

import androidx.compose.foundation.BorderStroke
import com.pureqr.app.ui.theme.brandFill
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pureqr.app.R
import com.pureqr.app.model.QrType

private data class TypeGroup(val title: String, val types: List<QrType>)

private val typeGroups = listOf(
    TypeGroup("Basics", listOf(QrType.TEXT, QrType.URL)),
    TypeGroup("Connect", listOf(QrType.WIFI, QrType.EMAIL, QrType.SMS, QrType.PHONE)),
    TypeGroup("Share", listOf(QrType.CONTACT, QrType.LOCATION, QrType.EVENT)),
    TypeGroup("Other", listOf(QrType.CRYPTO, QrType.BARCODE))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onTypeSelected: (QrType) -> Unit,
    onScanClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onHistoryClick) {
                        Icon(Icons.Default.History, contentDescription = "History")
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(paddingValues)
        ) {
            item(span = { GridItemSpan(2) }) {
                ScannerCard(onClick = onScanClick)
            }

            typeGroups.forEach { group ->
                item(span = { GridItemSpan(2) }) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp)
                    )
                }
                itemsIndexed(
                    group.types,
                    // An odd last tile takes the full row instead of leaving a gap
                    span = { index, _ ->
                        GridItemSpan(if (index == group.types.lastIndex && group.types.size % 2 == 1) 2 else 1)
                    }
                ) { _, type ->
                    QrTypeCard(type = type, onClick = { onTypeSelected(type) })
                }
            }
        }
    }
}

@Composable
fun ScannerCard(onClick: () -> Unit) {
    val (brand, onBrand) = brandFill()
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = brand),
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = onBrand.copy(alpha = 0.16f),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            tint = onBrand,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(20.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Scan QR Code",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = onBrand
                    )
                    Text(
                        text = "Camera or image, checked locally",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onBrand.copy(alpha = 0.85f)
                    )
                }

                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = onBrand
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrTypeCard(
    type: QrType,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        // One clear step above the background with a fine outline: the cards stand out in the dark
        // too, without the shadows that dark backgrounds swallow
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = getIconForType(type),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = type.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun getIconForType(type: QrType): ImageVector {
    return when (type) {
        QrType.TEXT -> Icons.Default.TextFields
        QrType.URL -> Icons.Default.Link
        QrType.WIFI -> Icons.Default.Wifi
        QrType.CONTACT -> Icons.Default.ContactPage
        QrType.EMAIL -> Icons.Default.Email
        QrType.SMS -> Icons.Default.Sms
        QrType.PHONE -> Icons.Default.Phone
        QrType.LOCATION -> Icons.Default.LocationOn
        QrType.EVENT -> Icons.Default.Event
        QrType.CRYPTO -> Icons.Default.CurrencyBitcoin
        QrType.BARCODE -> Icons.Default.QrCode
    }
}
