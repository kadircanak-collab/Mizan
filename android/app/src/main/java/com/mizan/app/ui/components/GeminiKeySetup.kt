package com.mizan.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.mizan.app.data.remote.DirectGeminiService
import com.mizan.app.domain.model.AiCallUsage
import com.mizan.app.domain.model.AiUsageStats
import com.mizan.app.domain.model.GeminiModelOption
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.theme.MizanShapeTokens
import java.util.Locale

/** Official Google pages the user is guided to. */
object GeminiLinks {
    const val CREATE_KEY = "https://aistudio.google.com/apikey"
    const val USAGE = "https://aistudio.google.com/usage"
    const val PRICING = "https://ai.google.dev/pricing"
}

/** Loose sanity check: Gemini keys are long, single-token strings (e.g. "AIza..."). */
fun looksLikeGeminiKey(raw: String?): Boolean {
    val k = raw?.trim().orEmpty()
    return k.length in 30..200 && k.none { it.isWhitespace() }
}

/** UI state of the key verification, shared by Profile and the Add Meal sheet. */
data class GeminiKeySetupStatus(
    val isVerifying: Boolean = false,
    val message: String? = null,
    val success: Boolean = false,
)

/**
 * Guided 3-step dialog for first-time users:
 *  1. Open Google AI Studio (free, Google account only)
 *  2. Press "Create API key" and copy it
 *  3. Paste here → Mizan verifies it with a tiny test call before saving
 */
@Composable
fun GeminiKeySetupDialog(
    status: GeminiKeySetupStatus,
    onVerify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var openedStudio by remember { mutableStateOf(false) }

    fun tryAutoPasteFromClipboard() {
        val clip = clipboard.getText()?.text
        if (keyInput.isBlank() && looksLikeGeminiKey(clip)) {
            keyInput = clip!!.trim()
        }
    }

    // Auto-fill if the key was already copied before opening, or right when returning from AI Studio.
    LaunchedEffect(Unit) {
        tryAutoPasteFromClipboard()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                tryAutoPasteFromClipboard()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(status.success) {
        if (status.success) {
            kotlinx.coroutines.delay(1200)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!status.isVerifying) onDismiss() },
        title = {
            Text(
                text = "Gemini'yi Bağla",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Katalogda olmayan yemekleri otomatik hesaplamak için ücretsiz bir Google anahtarı yeterli. Yaklaşık 1 dakika sürer, kredi kartı gerekmez.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                SetupStep(
                    number = 1,
                    title = "Google AI Studio'yu aç",
                    description = "Google hesabınla giriş yap. İlk girişte kullanım şartlarını onaylaman istenebilir.",
                    done = openedStudio,
                ) {
                    FilledTonalButton(
                        onClick = {
                            openedStudio = true
                            runCatching { uriHandler.openUri(GeminiLinks.CREATE_KEY) }
                        },
                        shape = MizanShapeTokens.Input,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI Studio'yu Aç", style = MaterialTheme.typography.labelMedium)
                    }
                }

                SetupStep(
                    number = 2,
                    title = "\"Create API key\" butonuna bas",
                    description = "Türkçe arayüzde \"API anahtarı oluştur\" yazar. Oluşan anahtarın yanındaki kopyala simgesine dokun.",
                    done = looksLikeGeminiKey(keyInput),
                )

                SetupStep(
                    number = 3,
                    title = "Mizan'a dön ve yapıştır",
                    description = "Anahtar panodaysa otomatik doldurulur.",
                    done = status.success,
                ) {
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it.trim() },
                        label = { Text("API anahtarı") },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showKey) "Gizle" else "Göster",
                                    )
                                }
                                IconButton(onClick = {
                                    clipboard.getText()?.text?.trim()?.let { keyInput = it }
                                }) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Panodan yapıştır")
                                }
                            }
                        },
                        shape = MizanShapeTokens.Input,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (!status.message.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (status.success) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (status.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (status.success) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                            )
                            Text(
                                text = status.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (status.success) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp).padding(top = 2.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Anahtar yalnızca bu telefonda saklanır ve sadece Google'a gönderilir. " +
                            "Ücretsiz katmanda Google, gönderilen yemek metinlerini ürünlerini geliştirmek için kullanabilir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onVerify(keyInput) },
                enabled = looksLikeGeminiKey(keyInput) && !status.isVerifying && !status.success,
                shape = MizanShapeTokens.Button,
            ) {
                if (status.isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Doğrulanıyor...")
                } else {
                    Text("Doğrula ve Kaydet")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !status.isVerifying) {
                Text("Vazgeç")
            }
        },
    )
}

@Composable
private fun SetupStep(
    number: Int,
    title: String,
    description: String,
    done: Boolean,
    content: (@Composable () -> Unit)? = null,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = CircleShape,
            color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(26.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (done) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = number.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content?.invoke()
        }
    }
}

// -------------------------------------------------------------------------
// Gemini Model Selector (Dropdown menu with Free / Paid badges & descriptions)
// -------------------------------------------------------------------------

@Composable
fun GeminiModelSelectorRow(
    selectedModelId: String,
    onSelectModel: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Gemini Modeli",
    models: List<GeminiModelOption> = DirectGeminiService.AVAILABLE_MODELS,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = remember(selectedModelId, models) {
        models.firstOrNull { it.id == selectedModelId } ?: DirectGeminiService.findModelOption(selectedModelId)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = current.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ModelTierPill(isFreeTier = current.isFreeTier, label = current.tierLabelTr)
                    }
                    Text(
                        text = "$label • ${current.descriptionTr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Model seç",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            models.forEachIndexed { index, option ->
                val isSelected = option.id == current.id
                DropdownMenuItem(
                    text = {
                        Column(
                            modifier = Modifier.padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = option.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                ModelTierPill(isFreeTier = option.isFreeTier, label = option.tierLabelTr)
                            }
                            Text(
                                text = option.descriptionTr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Seçili",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        if (option.id != selectedModelId) {
                            onSelectModel(option.id)
                        }
                    },
                )
                if (index < models.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelTierPill(isFreeTier: Boolean, label: String) {
    Surface(
        shape = CircleShape,
        color = if (isFreeTier) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isFreeTier) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            },
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

// -------------------------------------------------------------------------
// Token usage presentation
// -------------------------------------------------------------------------

fun formatTokens(value: Long): String = TurkishFormatter.formatInt(value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())

fun formatUsd(value: Double): String = when {
    value <= 0.0 -> "$0"
    value < 0.01 -> "<$0,01"
    else -> "$" + String.format(Locale.forLanguageTag("tr-TR"), "%.2f", value)
}

/**
 * Small footer shown under parse results: tells the user whether this analysis cost
 * tokens or came for free from the catalog / local cache, plus today's running total.
 */
@Composable
fun AiUsageFooter(
    parserSource: String?,
    lastUsage: AiCallUsage?,
    stats: AiUsageStats,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val modelDisplay = lastUsage?.let { DirectGeminiService.findModelOption(it.model).displayName }
    val headline = when {
        lastUsage != null ->
            "$modelDisplay • ${formatTokens(lastUsage.totalTokens.toLong())} token kullanıldı " +
                "(${formatTokens(lastUsage.inputTokens.toLong())} giriş + ${formatTokens(lastUsage.outputTokens.toLong())} çıkış)"
        parserSource == "ai_cache" -> "Bu analiz: daha önce sorulduğu için önbellekten geldi • 0 token (ücretsiz)"
        parserSource != null -> "Bu analiz: Mizan kataloğundan çekildi • 0 token (ücretsiz)"
        else -> null
    } ?: return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = headline,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (lastUsage != null) {
                Text(
                    text = "Ücretsiz katmanda $0 • Ücretli katmanda tahmini ≈ ${formatUsd(lastUsage.estimatedCostUsd)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (stats.todayRequests > 0 || stats.monthRequests > 0) {
                Text(
                    text = "Bugün ${stats.todayRequests} Gemini isteği (${formatTokens(stats.todayTokens)} token) • " +
                        "Bu ay ${formatTokens(stats.monthTokens)} token (≈ ${formatUsd(stats.monthEstimatedCostUsd)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (lastUsage != null || stats.todayRequests > 0) {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(GeminiLinks.USAGE) } },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Kalan hakkını AI Studio'da gör",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
