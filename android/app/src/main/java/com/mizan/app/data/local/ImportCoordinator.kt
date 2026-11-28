package com.mizan.app.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mizan.app.data.repository.IngredientSubmission
import com.mizan.app.data.repository.MizanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

data class ImportCompletedEvent(
    val logDate: LocalDate,
    val messageTr: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Coordinates all Gemini import entry points (Watched Folder, Android Share, File Open, Clipboard)
 * into a single preview-and-confirm modal experience.
 */
class ImportCoordinator(
    context: Context,
    private val prefs: PreferencesManager,
    private val scanner: WatchedFolderScanner,
) {
    private val appContext = context.applicationContext

    private val _pendingBatch = MutableStateFlow<PendingImportBatch?>(null)
    val pendingBatch: StateFlow<PendingImportBatch?> = _pendingBatch.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _watchedFolderLabel = MutableStateFlow(prefs.getWatchedFolderLabel())
    val watchedFolderLabel: StateFlow<String?> = _watchedFolderLabel.asStateFlow()

    private val _importCompletedEvent = MutableStateFlow<ImportCompletedEvent?>(null)
    val importCompletedEvent: StateFlow<ImportCompletedEvent?> = _importCompletedEvent.asStateFlow()

    fun setWatchedFolder(treeUri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val label = WatchedFolderScanner.friendlyFolderLabel(treeUri)
        prefs.saveWatchedFolder(treeUri.toString(), label)
        _watchedFolderLabel.value = label
    }

    fun clearWatchedFolder() {
        prefs.saveWatchedFolder(null, null)
        _watchedFolderLabel.value = null
    }

    suspend fun scanWatchedFolder(): Boolean = withContext(Dispatchers.IO) {
        if (_pendingBatch.value != null) return@withContext false
        val uriStr = prefs.getWatchedFolderUri() ?: return@withContext false
        val processed = prefs.getProcessedImportFingerprints()
        val found = scanner.scanFolderForNewBatch(uriStr, processed) ?: return@withContext false
        _pendingBatch.value = found
        true
    }

    suspend fun offerFileUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val parsed = scanner.readSingleFile(uri) ?: return@withContext false
        _pendingBatch.value = parsed
        true
    }

    fun offerRawText(
        rawText: String,
        sourceLabel: String,
        requireFormatMarker: Boolean = false,
        checkProcessed: Boolean = false,
    ): Boolean {
        val parsed = MizanJsonImporter.parse(
            rawText = rawText,
            sourceLabel = sourceLabel,
            requireFormatMarker = requireFormatMarker,
        ) ?: return false

        if (checkProcessed && parsed.fingerprint in prefs.getProcessedImportFingerprints()) {
            return false
        }
        _pendingBatch.value = parsed
        return true
    }

    fun toggleMealSelection(uid: Int) {
        _pendingBatch.update { batch ->
            batch?.copy(
                items = batch.items.map { item ->
                    if (item.uid == uid) item.copy(selected = !item.selected) else item
                }
            )
        }
    }

    fun dismissPendingBatch() {
        _pendingBatch.value?.let { batch ->
            prefs.markImportFingerprintProcessed(batch.fingerprint)
        }
        _pendingBatch.value = null
    }

    suspend fun confirmImport(repository: MizanRepository): Result<String> {
        val batch = _pendingBatch.value ?: return Result.failure(IllegalStateException("Aktarılacak veri yok"))
        val selected = batch.selectedItems
        if (selected.isEmpty()) {
            return Result.failure(IllegalArgumentException("En az bir öğün seçmelisin."))
        }

        _isImporting.value = true
        return try {
            for (item in selected) {
                if (item.isComposite && item.ingredients.isNotEmpty()) {
                    val submissions = item.ingredients.map { ing ->
                        IngredientSubmission(
                            foodItemId = ing.foodItemId,
                            name = ing.name,
                            iconKey = ing.iconKey,
                            quantity = ing.quantity,
                            unit = ing.unit,
                            grams = ing.grams,
                            nutrition = ing.nutrition,
                        )
                    }
                    repository.createCompositeMeal(
                        logDate = batch.logDate,
                        mealType = item.mealType,
                        name = item.name,
                        ingredients = submissions,
                        iconKey = item.iconKey,
                        quantity = item.quantity,
                        unit = item.unit,
                    )
                } else {
                    repository.createSimpleMeal(
                        logDate = batch.logDate,
                        mealType = item.mealType,
                        foodItemId = null,
                        quantity = item.quantity,
                        unit = item.unit,
                        grams = item.grams,
                        name = item.name,
                        iconKey = item.iconKey,
                        nutrition = item.nutrition,
                    )
                }
            }
            prefs.markImportFingerprintProcessed(batch.fingerprint)
            val totalKcal = batch.selectedTotalNutrition.calories.roundToInt()
            val msg = "Gemini'den ${selected.size} öğün ($totalKcal kcal) eklendi"
            _pendingBatch.value = null
            _importCompletedEvent.value = ImportCompletedEvent(
                logDate = batch.logDate,
                messageTr = msg,
            )
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isImporting.value = false
        }
    }

    fun consumeImportCompletedEvent() {
        _importCompletedEvent.value = null
    }
}
