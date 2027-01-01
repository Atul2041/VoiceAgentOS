package com.voiceagent.os.core.agent

import android.content.Context
import com.voiceagent.os.core.tools.ToolRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class BrainTaskStatus(val label: String) {
    RUNNING("RUNNING"),
    DONE("DONE"),
    FAILED("FAILED"),
    CANCELLED("CANCELLED")
}

data class BrainTask(
    val id: String,
    val title: String,
    val category: String, // "PHONE", "SCREEN", "CODE", "RESEARCH", "TERMUX", "PARALLEL"
    val status: BrainTaskStatus,
    val resultSummary: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long = 0L
)

/**
 * AURA Super-Brain Core:
 * Coordinates parallel multi-tasking workers, chained screen/phone automation workflows,
 * and live background task monitoring without blocking voice or chat interaction.
 */
object AuraBrainCore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _tasks = MutableStateFlow<List<BrainTask>>(emptyList())
    val tasks: StateFlow<List<BrainTask>> = _tasks.asStateFlow()

    private const val MAX_HISTORY = 30

    fun activeCount(): Int = _tasks.value.count { it.status == BrainTaskStatus.RUNNING }

    fun submitBackgroundTask(
        context: Context,
        title: String,
        category: String = "AUTOMATION",
        onComplete: ((BrainTask) -> Unit)? = null,
        block: suspend () -> Result<String>
    ): BrainTask {
        val id = "t_${System.nanoTime()}"
        val task = BrainTask(id = id, title = title.take(64), category = category, status = BrainTaskStatus.RUNNING)
        _tasks.value = (listOf(task) + _tasks.value).take(MAX_HISTORY)

        val job = scope.launch {
            val res = QuantumBrainEngine.executeResilient(
                label = task.title,
                timeoutMs = 180_000L,
                maxRetries = 0,
                onTimeoutFallback = { Result.failure(IllegalStateException("Watchdog timeout (180s)")) },
                onErrorFallback = { Result.failure(it) },
                block = { block() }
            )
            val finalStatus = if (res.isSuccess) BrainTaskStatus.DONE else BrainTaskStatus.FAILED
            val summary = res.getOrElse { it.localizedMessage ?: "Failed" }.take(220)
            val updated = task.copy(status = finalStatus, resultSummary = summary, finishedAt = System.currentTimeMillis())
            updateTask(updated)
            activeJobs.remove(id)
            ActivityLogStore.record(
                context = context,
                category = ActivityCategory.TOOL,
                title = "BrainCore: ${updated.title}",
                detail = summary,
                success = res.isSuccess
            )
            onComplete?.invoke(updated)
        }
        activeJobs[id] = job
        return task
    }

    /**
     * Executes multiple independent tools simultaneously in fault-isolated parallel coroutines.
     * Watchdog timeouts ensure one hung tool can never freeze sibling tasks.
     * Tools that require explicit confirmation are skipped so safety gates are preserved.
     */
    suspend fun executeParallelTools(
        context: Context,
        specs: List<Pair<String, Map<String, Any?>>>
    ): List<String> = coroutineScope {
        val batchId = "par_${System.nanoTime()}"
        val batchTask = BrainTask(
            id = batchId,
            title = "Parallel (${specs.size}): ${specs.joinToString(", ") { it.first }}".take(64),
            category = "PARALLEL",
            status = BrainTaskStatus.RUNNING
        )
        _tasks.value = (listOf(batchTask) + _tasks.value).take(MAX_HISTORY)

        val results = specs.map { (toolName, args) ->
            async(Dispatchers.IO) {
                val tool = ToolRegistry.getTool(toolName)
                if (tool == null) {
                    "$toolName: टूल नहीं मिला"
                } else if (tool.requiresConfirmation) {
                    "$toolName: सुरक्षा के लिए यूज़र कन्फर्मेशन ज़रूरी है (अलग से चलाएँ)"
                } else {
                    val timeoutMs = if (toolName in LONG_RUNNING_TOOLS) 180_000L else 25_000L
                    QuantumBrainEngine.executeResilient(
                        label = toolName,
                        timeoutMs = timeoutMs,
                        maxRetries = 0,
                        onTimeoutFallback = { "$toolName: ⏱ टाइमआउट रोका गया (${timeoutMs / 1000}s)" },
                        onErrorFallback = { "$toolName: त्रुटि (${it.localizedMessage})" }
                    ) {
                        val r = tool.execute(context, args)
                        "$toolName: ${if (r.success) "✓" else "✗"} ${r.message.take(120)}"
                    }
                }
            }
        }.awaitAll()

        updateTask(
            batchTask.copy(
                status = BrainTaskStatus.DONE,
                resultSummary = results.joinToString(" | ").take(220),
                finishedAt = System.currentTimeMillis()
            )
        )
        results
    }

    /**
     * Executes an ordered phone + screen automation chain (e.g. open_app -> read_screen -> tap -> type)
     * with watchdog timeouts and one automatic retry on transient UI rendering misses.
     */
    suspend fun executeWorkflow(
        context: Context,
        name: String,
        steps: List<Pair<String, Map<String, Any?>>>,
        delayMs: Long = 800L,
        continueOnError: Boolean = false
    ): List<String> {
        val wfId = "wf_${System.nanoTime()}"
        val task = BrainTask(
            id = wfId,
            title = "Workflow: $name (${steps.size} steps)".take(64),
            category = "SCREEN",
            status = BrainTaskStatus.RUNNING
        )
        _tasks.value = (listOf(task) + _tasks.value).take(MAX_HISTORY)

        val logs = mutableListOf<String>()
        var allOk = true
        for ((idx, pair) in steps.withIndex()) {
            val (toolName, args) = pair
            val tool = ToolRegistry.getTool(toolName)
            if (tool == null) {
                logs.add("${idx + 1}. $toolName: नहीं मिला")
                allOk = false
                if (!continueOnError) break else continue
            }
            if (tool.requiresConfirmation) {
                logs.add("${idx + 1}. $toolName: कन्फर्मेशन ज़रूरी — यहाँ रोका गया")
                allOk = false
                break
            }
            val timeoutMs = if (toolName in LONG_RUNNING_TOOLS) 180_000L else 30_000L
            val r = QuantumBrainEngine.executeResilient(
                label = "wf:$toolName",
                timeoutMs = timeoutMs,
                maxRetries = 1,
                baseBackoffMs = 500L,
                isRetryable = { res ->
                    !res.success && (
                        res.message.contains("नहीं मिला") ||
                            res.message.contains("not found", ignoreCase = true) ||
                            res.message.contains("screen", ignoreCase = true)
                        )
                },
                onTimeoutFallback = { com.voiceagent.os.core.tools.ToolResult(false, "टाइमआउट (${timeoutMs / 1000}s) रोका गया।") },
                onErrorFallback = { com.voiceagent.os.core.tools.ToolResult(false, "त्रुटि: ${it.localizedMessage}") }
            ) {
                tool.execute(context, args)
            }
            logs.add("${idx + 1}. $toolName: ${if (r.success) "✓" else "✗"} ${r.message.take(90)}")
            if (!r.success) {
                allOk = false
                if (!continueOnError) break
            }
            if (idx < steps.lastIndex && delayMs > 0) delay(delayMs.coerceIn(150L, 4000L))
        }

        updateTask(
            task.copy(
                status = if (allOk) BrainTaskStatus.DONE else BrainTaskStatus.FAILED,
                resultSummary = logs.joinToString(" → ").take(220),
                finishedAt = System.currentTimeMillis()
            )
        )
        return logs
    }

    private val LONG_RUNNING_TOOLS = setOf(
        "build_app_with_subagents",
        "deep_research",
        "termux_run_command",
        "run_phone_workflow"
    )

    fun cancelTask(id: String): Boolean {
        val job = activeJobs.remove(id) ?: return false
        job.cancel()
        val existing = _tasks.value.firstOrNull { it.id == id } ?: return true
        updateTask(existing.copy(status = BrainTaskStatus.CANCELLED, resultSummary = "Cancelled by user", finishedAt = System.currentTimeMillis()))
        return true
    }

    fun cancelAll() {
        activeJobs.keys.toList().forEach { cancelTask(it) }
    }

    fun clearFinished() {
        _tasks.value = _tasks.value.filter { it.status == BrainTaskStatus.RUNNING }
    }

    private fun updateTask(updated: BrainTask) {
        _tasks.value = _tasks.value.map { if (it.id == updated.id) updated else it }
    }
}
