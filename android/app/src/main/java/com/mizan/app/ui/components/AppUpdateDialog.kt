package com.mizan.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mizan.app.data.remote.AppReleaseInfo
import com.mizan.app.data.remote.UpdateUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AppUpdateDialog(
    state: UpdateUiState,
    currentVersion: String,
    onStartDownload: (AppReleaseInfo) -> Unit,
    onInstallNow: (File) -> Unit,
    onOpenPermissionSettings: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    when (state) {
        is UpdateUiState.Available -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                },
                title = {
                    Text(
                        text = "Yeni Güncelleme Hazır!",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "v$currentVersion → v${state.release.versionName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (state.release.releaseNotes.isNotBlank()) {
                            Text(
                                text = state.release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.release.apkSizeBytes > 0) {
                            val mb = state.release.apkSizeBytes / (1024.0 * 1024.0)
                            Text(
                                text = "Paket boyutu: %.1f MB".format(mb),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { onStartDownload(state.release) }) {
                        Text("İndir ve Kur")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Sonra")
                    }
                },
            )
        }

        is UpdateUiState.Downloading -> {
            AlertDialog(
                onDismissRequest = { /* keep visible while downloading */ },
                title = {
                    Text(
                        text = "Mizan v${state.release.versionName} İndiriliyor...",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "GitHub'dan indiriliyor...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "%${(state.progress * 100f).roundToInt()}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                confirmButton = {},
            )
        }

        is UpdateUiState.AwaitingPermission -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        text = "Tek Seferlik Yükleme İzni",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                text = {
                    Text(
                        text = "Mizan v${state.release.versionName} indirildi. Uygulama içinden kurabilmek için açılan ekranda \"Bu kaynaktan uygulamalara izin ver\" seçeneğini açıp geri dönmen yeterli; kurulum otomatik devam edecek.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                confirmButton = {
                    Button(onClick = onOpenPermissionSettings) {
                        Text("İzin Ayarını Aç")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Kapat")
                    }
                },
            )
        }

        is UpdateUiState.Installing -> {
            AlertDialog(
                onDismissRequest = {},
                title = {
                    Text(
                        text = "v${state.release.versionName} Hazırlanıyor...",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            text = "Kurulum penceresi açılıyor, lütfen bekle...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { onInstallNow(state.apkFile) }) {
                        Text("Tekrar Dene")
                    }
                },
            )
        }

        is UpdateUiState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        text = "Kuruluma Hazır (v${state.release.versionName})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                text = {
                    Text(
                        text = "APK indirildi. İlk kez güncelliyorsan Android \"Bu kaynaktan uygulamalara izin ver\" iznini isteyebilir; izni açtıktan sonra \"Yükle\"ye dokunman yeterli.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                confirmButton = {
                    Button(onClick = { onInstallNow(state.apkFile) }) {
                        Text("Kurulumu Aç")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Kapat")
                    }
                },
            )
        }

        else -> Unit
    }
}
