package com.ldlywt.note.ai

import android.util.Log
import com.ldlywt.note.bean.PendingDay
import com.ldlywt.note.bean.Summary
import com.ldlywt.note.bean.SummaryStatus
import com.ldlywt.note.db.repo.SummaryRepository
import com.ldlywt.note.utils.SettingsPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SummaryRunState {
    data object Idle : SummaryRunState
    data class Running(val day: String, val index: Int, val total: Int) : SummaryRunState
    data class Finished(val success: Int, val failed: Int, val remaining: Int) : SummaryRunState
}

/**
 * 每天首次打开 App 时补做往日缺失的摘要。
 * 纯协程实现：进程被杀只会中断当前一天，已完成的天已入库，下次打开从缺口继续。
 */
@Singleton
class SummaryRunner @Inject constructor(
    private val repository: SummaryRepository,
    private val aiClient: AiClient,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val _state = MutableStateFlow<SummaryRunState>(SummaryRunState.Idle)
    val state: StateFlow<SummaryRunState> = _state.asStateFlow()

    fun triggerIfNeeded() {
        scope.launch { runIfNeeded() }
    }

    fun triggerManual() {
        scope.launch { runBatch() }
    }

    fun regenerate(day: String) {
        scope.launch { regenerateDay(day) }
    }

    private suspend fun runIfNeeded() {
        if (!mutex.tryLock()) return
        try {
            val settings = readSettings()
            val today = LocalDate.now().toString()
            if (!settings.autoOnOpen || settings.apiKey.isBlank()) return
            if (settings.lastCheckDate == today) return
            processPending(today, settings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "auto summary failed", e)
            _state.value = SummaryRunState.Finished(0, 1, pendingRemainingSafely())
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun runBatch() {
        if (!mutex.tryLock()) return
        try {
            val settings = readSettings()
            val today = LocalDate.now().toString()
            if (settings.apiKey.isBlank()) {
                _state.value = SummaryRunState.Finished(0, 0, repository.pendingDayCount(today))
                return
            }
            processPending(today, settings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "manual summary failed", e)
            _state.value = SummaryRunState.Finished(0, 1, pendingRemainingSafely())
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun regenerateDay(day: String) {
        if (!mutex.tryLock()) return
        try {
            val settings = readSettings()
            val notes = repository.getNotesOfDay(day)
            repository.delete(day)
            val today = LocalDate.now().toString()
            if (settings.apiKey.isBlank() || notes.isEmpty()) {
                _state.value = SummaryRunState.Finished(0, 0, repository.pendingDayCount(today))
                return
            }
            val pending = PendingDay(
                day = day,
                noteCount = notes.size,
                maxUpdateTime = notes.maxOf { it.updateTime },
            )
            _state.value = SummaryRunState.Running(day, 1, 1)
            val error = summarizeDay(pending, settings)
            val remaining = repository.pendingDayCount(today)
            _state.value = SummaryRunState.Finished(
                success = if (error == null) 1 else 0,
                failed = if (error == null) 0 else 1,
                remaining = remaining,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "regenerate $day failed", e)
            _state.value = SummaryRunState.Finished(0, 1, pendingRemainingSafely())
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun pendingRemainingSafely(): Int =
        runCatching { repository.pendingDayCount(LocalDate.now().toString()) }.getOrDefault(0)

    private suspend fun processPending(today: String, settings: AiSettings) {
        val pending = repository.pendingDays(today, BATCH_DAYS)
        if (pending.isEmpty()) {
            _state.value = SummaryRunState.Finished(0, 0, 0)
            SettingsPreferences.changeAiLastCheckDate(today)
            return
        }

        var success = 0
        var failed = 0
        for ((index, day) in pending.withIndex()) {
            _state.value = SummaryRunState.Running(day.day, index + 1, pending.size)
            val error = summarizeDay(day, settings)
            if (error == null) {
                success++
            } else {
                failed++
                break
            }
        }

        val remaining = repository.pendingDayCount(today)
        _state.value = SummaryRunState.Finished(success, failed, remaining)
        if (remaining == 0) {
            SettingsPreferences.changeAiLastCheckDate(today)
        }
    }

    private suspend fun summarizeDay(day: PendingDay, settings: AiSettings): AiError? {
        val notes = repository.getNotesOfDay(day.day)
        if (notes.isEmpty()) return null

        val prompt = PromptBuilder.build(day.day, notes)
        return when (
            val result = aiClient.complete(
                apiKey = settings.apiKey,
                baseUrl = settings.baseUrl,
                model = settings.model,
                timeoutSeconds = settings.timeoutSeconds,
                systemPrompt = prompt.system,
                userPrompt = prompt.user,
            )
        ) {
            is AiResult.Success -> {
                repository.save(
                    Summary(
                        date = day.day,
                        content = result.content,
                        status = SummaryStatus.SUCCESS,
                        errorMessage = null,
                        model = settings.model,
                        generatedAt = System.currentTimeMillis(),
                        sourceMaxUpdateTime = day.maxUpdateTime,
                        sourceNoteCount = notes.size,
                    )
                )
                null
            }

            is AiResult.Failure -> {
                repository.save(
                    Summary(
                        date = day.day,
                        content = "",
                        status = SummaryStatus.FAILED,
                        errorMessage = result.error.name,
                        model = settings.model,
                        generatedAt = System.currentTimeMillis(),
                        sourceMaxUpdateTime = day.maxUpdateTime,
                        sourceNoteCount = notes.size,
                    )
                )
                result.error
            }
        }
    }

    private suspend fun readSettings(): AiSettings = AiSettings(
        apiKey = SettingsPreferences.aiApiKey.first().orEmpty().trim(),
        baseUrl = SettingsPreferences.aiBaseUrl.first().orEmpty().trim(),
        model = SettingsPreferences.aiModel.first().orEmpty().trim(),
        timeoutSeconds = SettingsPreferences.aiTimeoutSeconds.first().toLong(),
        autoOnOpen = SettingsPreferences.aiAutoOnOpen.first(),
        lastCheckDate = SettingsPreferences.aiLastCheckDate.first().orEmpty(),
    )

    private data class AiSettings(
        val apiKey: String,
        val baseUrl: String,
        val model: String,
        val timeoutSeconds: Long,
        val autoOnOpen: Boolean,
        val lastCheckDate: String,
    )

    private companion object {
        const val TAG = "SummaryRunner"
        const val BATCH_DAYS = 3
    }
}
