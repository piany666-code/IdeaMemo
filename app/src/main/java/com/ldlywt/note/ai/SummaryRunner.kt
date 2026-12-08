package com.ldlywt.note.ai

import android.util.Base64
import android.util.Log
import com.ldlywt.note.bean.Attachment
import com.ldlywt.note.bean.PendingDay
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
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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
        Log.i(TAG, "manual summary requested")
        scope.launch { runBatch() }
    }

    fun regenerate(day: String) {
        scope.launch { regenerateDay(day) }
    }

    private suspend fun runIfNeeded() {
        if (!mutex.tryLock()) return
        try {
            // 旧版本只存了摘要行，这里补成时间流记录
            repository.backfillSummaryNotes()
            val settings = readSettings()
            val today = LocalDate.now().toString()
            if (!settings.autoOnOpen || settings.apiKey.isBlank()) return
            if (settings.lastCheckDate == today) return
            processPending(today, settings, includeToday = false)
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
        if (!mutex.tryLock()) {
            Log.i(TAG, "manual summary ignored: another run is in progress")
            return
        }
        try {
            val settings = readSettings()
            val today = LocalDate.now().toString()
            Log.i(TAG, "manual batch start, keyConfigured=${settings.apiKey.isNotBlank()}, model=${settings.model}")
            if (settings.apiKey.isBlank()) {
                _state.value = SummaryRunState.Finished(0, 0, repository.pendingDayCount(today))
                return
            }
            // 手动触发把今天也算进去，方便当天记录立即成摘要和测试
            processPending(today, settings, includeToday = true)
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

    private suspend fun processPending(today: String, settings: AiSettings, includeToday: Boolean) {
        val pending = repository.pendingDays(today, BATCH_DAYS, includeToday)
        if (pending.isEmpty()) {
            Log.i(TAG, "no pending days")
            _state.value = SummaryRunState.Finished(0, 0, 0)
            if (!includeToday) {
                SettingsPreferences.changeAiLastCheckDate(today)
            }
            return
        }
        Log.i(TAG, "summarizing ${pending.size} day(s): ${pending.joinToString { it.day }}")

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
        val existing = repository.getByDate(day.day)
        val notes = repository.getNotesOfDay(day.day)
        if (notes.isEmpty()) return null

        val prompt = PromptBuilder.build(day.day, notes)
        val images = loadImages(notes)
        val userPrompt = if (images.isEmpty()) {
            prompt.user
        } else {
            prompt.user + "\n\n（以上记录随附 ${images.size} 张图片，已按记录顺序附在本消息后。）"
        }
        Log.i(TAG, "summarize ${day.day}: notes=${notes.size}, images=${images.size}")

        var result = aiClient.complete(
            apiKey = settings.apiKey,
            baseUrl = settings.baseUrl,
            model = settings.model,
            timeoutSeconds = settings.timeoutSeconds,
            systemPrompt = prompt.system,
            userPrompt = userPrompt,
            images = images,
        )
        // 当前模型不支持图片时，退回纯文本，保证摘要仍能生成
        if (result is AiResult.Failure && result.error == AiError.BAD_REQUEST && images.isNotEmpty()) {
            Log.w(TAG, "image request rejected, retry without images")
            result = aiClient.complete(
                apiKey = settings.apiKey,
                baseUrl = settings.baseUrl,
                model = settings.model,
                timeoutSeconds = settings.timeoutSeconds,
                systemPrompt = prompt.system,
                userPrompt = prompt.user,
                images = emptyList(),
            )
        }

        return when (result) {
            is AiResult.Success -> {
                repository.saveGeneratedSummary(
                    day = day.day,
                    content = result.content,
                    notes = notes,
                    model = settings.model,
                    sourceMaxUpdateTime = day.maxUpdateTime,
                    existing = existing,
                )
                null
            }

            is AiResult.Failure -> {
                repository.saveFailure(
                    day = day.day,
                    error = result.error.name,
                    model = settings.model,
                    sourceMaxUpdateTime = day.maxUpdateTime,
                    sourceNoteCount = notes.size,
                    existing = existing,
                )
                result.error
            }
        }
    }

    /** 按记录时间顺序读出当天的图片，转成 data URL 内联进请求；超过上限的图片自动跳过。 */
    private fun loadImages(notes: List<com.ldlywt.note.bean.Note>): List<ChatImage> {
        val images = mutableListOf<ChatImage>()
        var totalBytes = 0
        var index = 0
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        outer@ for (note in notes.sortedBy { it.createTime }) {
            val time = Instant.ofEpochMilli(note.createTime)
                .atZone(ZoneId.systemDefault())
                .format(timeFormatter)
            for (attachment in note.attachments) {
                if (attachment.type != Attachment.Type.IMAGE) continue
                if (images.size >= MAX_IMAGES) break@outer
                val file = File(attachment.path)
                if (!file.isFile) continue
                val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
                if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) continue
                if (totalBytes + bytes.size > MAX_TOTAL_IMAGE_BYTES) break@outer
                totalBytes += bytes.size
                index++
                images += ChatImage(
                    dataUrl = "data:${detectImageMime(bytes)};base64," +
                            Base64.encodeToString(bytes, Base64.NO_WRAP),
                    caption = "图片$index（记录时间 $time）：",
                )
            }
        }
        return images
    }

    private fun detectImageMime(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte()
        ) return "image/jpeg"
        if (bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte()
        ) return "image/png"
        if (bytes.size >= 4 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte()
        ) return "image/gif"
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[8] == 'W'.code.toByte()
        ) return "image/webp"
        return "image/jpeg"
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
        const val MAX_IMAGES = 4
        const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
        const val MAX_TOTAL_IMAGE_BYTES = 12 * 1024 * 1024
    }
}
