package com.voiceagent.os.core.agent

import com.voiceagent.os.core.voice.LlmProviderMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

data class ProviderAmplitude(
    val mode: LlmProviderMode,
    val amplitude: Double,
    val phaseRad: Double,
    val bornProbability: Double,
    val avgLatencyMs: Long,
    val successCount: Int,
    val errorCount: Int,
    val consecutiveErrors: Int,
    val circuitOpen: Boolean,
    val lastError: String = ""
)

data class QuantumTelemetry(
    val coherencePercent: Int = 100,
    val providerStates: List<ProviderAmplitude> = emptyList(),
    val totalSuccesses: Int = 0,
    val totalHealed: Int = 0,
    val totalFailovers: Int = 0,
    val totalTimeoutsCaught: Int = 0,
    val totalLoopsBroken: Int = 0,
    val lastEvent: String = "Quantum-inspired core ready (coherent)",
    val lastAnnealResult: String = ""
)

data class AnnealDecision(
    val selectedOption: String,
    val energy: Double,
    val distribution: Map<String, Double>,
    val iterations: Int
)

/**
 * Quantum-Inspired Fault-Tolerant Brain Engine (Classical Simulation on Android CPU).
 *
 * Honesty note: Android devices do not contain physical qubits/QPUs. This module applies
 * proven quantum-inspired mathematics on standard ARM hardware to eliminate stalls & deadlocks:
 *  - Complex amplitude state vectors |ψ⟩ = Σ αᵢ |providerᵢ⟩ with Born-rule probability P(i) = |αᵢ|² / Σ|αⱼ|²
 *  - Destructive interference phase shifting (circuit breakers) for failing/rate-limited endpoints
 *  - Quantum-tunneling recovery so the brain never permanently locks out all providers
 *  - Simulated quantum annealing scheduler for multi-option selection & retry backoff
 *  - 3-layer watchdog error correction (timeouts, auto-retry, failover, and cycle breaking)
 */
object QuantumBrainEngine {

    private data class MutableNode(
        var amplitude: Double = 1.0,
        var phaseRad: Double = 0.0,
        var avgLatencyMs: Long = 1200L,
        var successCount: Int = 0,
        var errorCount: Int = 0,
        var consecutiveErrors: Int = 0,
        var cooldownUntilMs: Long = 0L,
        var lastError: String = ""
    )

    private val nodes = ConcurrentHashMap<LlmProviderMode, MutableNode>()
    private val _telemetry = MutableStateFlow(QuantumTelemetry())
    val telemetry: StateFlow<QuantumTelemetry> = _telemetry.asStateFlow()

    @Volatile private var totalSuccesses = 0
    @Volatile private var totalHealed = 0
    @Volatile private var totalFailovers = 0
    @Volatile private var totalTimeoutsCaught = 0
    @Volatile private var totalLoopsBroken = 0
    @Volatile private var lastEvent = "Quantum-inspired core ready (coherent)"
    @Volatile private var lastAnnealResult = ""

    private fun nodeFor(mode: LlmProviderMode): MutableNode =
        nodes.getOrPut(mode) { MutableNode() }

    /**
     * Effective real amplitude projected by phase interference cos(φ/2).
     * High phase error shifts destructively suppress probability without zeroing tunneling.
     */
    private fun effectiveAmplitude(n: MutableNode, now: Long): Double {
        val interference = cos(n.phaseRad * 0.5).coerceAtLeast(0.08)
        val breakerFactor = if (now < n.cooldownUntilMs) 0.10 else 1.0
        return (n.amplitude * interference * breakerFactor).coerceAtLeast(0.02)
    }

    /**
     * Orders candidate providers using Born-rule probability P(i) = |α_eff,i|² / Σ|α_eff,j|².
     * If `preferred` is non-null (explicit user choice), it stays FIRST unless its circuit breaker
     * is currently open; otherwise healthy providers lead and cooled-down ones act as last resort.
     */
    fun rankProviders(
        configured: List<LlmProviderMode>,
        preferred: LlmProviderMode? = null
    ): List<LlmProviderMode> {
        if (configured.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val scored = configured.map { mode ->
            val n = nodeFor(mode)
            val eff = effectiveAmplitude(n, now)
            val weight = eff.pow(2.0)
            Triple(mode, weight, now < n.cooldownUntilMs)
        }
        val ranked = scored.sortedWith(
            compareBy<Triple<LlmProviderMode, Double, Boolean>> { it.third } // healthy first
                .thenByDescending { it.second } // highest Born probability
        ).map { it.first }

        val finalOrder = if (preferred != null && preferred in ranked) {
            listOf(preferred) + ranked.filterNot { it == preferred }
        } else {
            ranked
        }

        // Refresh telemetry snapshot whenever ranking runs
        publishTelemetry(configured, now)
        return finalOrder
    }

    fun recordProviderSuccess(mode: LlmProviderMode, latencyMs: Long, wasFailover: Boolean = false) {
        val n = nodeFor(mode)
        synchronized(n) {
            n.successCount += 1
            n.consecutiveErrors = 0
            n.cooldownUntilMs = 0L
            n.lastError = ""
            n.avgLatencyMs = ((n.avgLatencyMs * 0.7) + (latencyMs.coerceAtLeast(1L) * 0.3)).toLong()
            val speedFitness = (1.0 - (latencyMs / 25_000.0)).coerceIn(0.15, 1.0)
            val targetAmp = 0.70 + (0.65 * speedFitness)
            n.amplitude = (n.amplitude * 0.72 + targetAmp * 0.28).coerceIn(0.15, 1.50)
            // Phase relaxation back toward coherent ground state φ -> 0
            n.phaseRad = (n.phaseRad * 0.35).coerceAtLeast(0.0)
        }
        totalSuccesses += 1
        if (wasFailover) {
            totalFailovers += 1
            lastEvent = "Failover succeeded on ${mode.name} (${latencyMs}ms)"
        } else {
            lastEvent = "${mode.name} coherent (${latencyMs}ms)"
        }
        publishTelemetry(nodes.keys.toList())
    }

    fun recordProviderFailure(mode: LlmProviderMode, errorMsg: String) {
        val now = System.currentTimeMillis()
        val lower = errorMsg.lowercase()
        val isAuthError = lower.contains("401") || lower.contains("403") || lower.contains("invalid api") || lower.contains("unauthorized")
        val isRateLimit = lower.contains("429") || lower.contains("rate limit") || lower.contains("quota")
        val n = nodeFor(mode)
        synchronized(n) {
            n.errorCount += 1
            n.consecutiveErrors += 1
            n.lastError = errorMsg.take(100)
            // Destructive interference phase shift φ -> φ + Δφ
            val deltaPhase = if (isAuthError) PI * 0.65 else if (isRateLimit) PI * 0.45 else PI / 3.0
            n.phaseRad = (n.phaseRad + deltaPhase).coerceAtMost(PI)
            n.amplitude = (n.amplitude * 0.70).coerceAtLeast(0.10)
            val cooldownMs = when {
                isAuthError -> 120_000L
                isRateLimit -> 45_000L
                n.consecutiveErrors >= 3 -> 60_000L
                n.consecutiveErrors == 2 -> 30_000L
                else -> 12_000L
            }
            n.cooldownUntilMs = now + cooldownMs
        }
        lastEvent = "${mode.name} phase-shifted (${errorMsg.take(42)})"
        publishTelemetry(nodes.keys.toList(), now)
    }

    fun recordTimeoutCaught(label: String) {
        totalTimeoutsCaught += 1
        lastEvent = "Watchdog caught hang: ${label.take(40)}"
        publishTelemetry(nodes.keys.toList())
    }

    fun recordHealed(label: String) {
        totalHealed += 1
        lastEvent = "Self-healed: ${label.take(44)}"
        publishTelemetry(nodes.keys.toList())
    }

    fun recordLoopBroken(toolName: String) {
        totalLoopsBroken += 1
        lastEvent = "Cycle broken on '$toolName'"
        publishTelemetry(nodes.keys.toList())
    }

    fun recordFailoverAttempt(fromMode: LlmProviderMode, toMode: LlmProviderMode, reason: String) {
        totalFailovers += 1
        lastEvent = "Failover ${fromMode.name} → ${toMode.name} (${reason.take(28)})"
        publishTelemetry(nodes.keys.toList())
    }

    /**
     * Layer 1 & 2 Watchdog Execution:
     * Runs any suspending operation with a strict timeout and optional quantum-annealed retry jitter.
     * Always rethrows CancellationException to preserve structured concurrency.
     */
    suspend fun <T> executeResilient(
        label: String,
        timeoutMs: Long = 25_000L,
        maxRetries: Int = 1,
        baseBackoffMs: Long = 350L,
        isRetryable: (T) -> Boolean = { false },
        onTimeoutFallback: () -> T,
        onErrorFallback: (Throwable) -> T,
        block: suspend () -> T
    ): T {
        var attempt = 0
        while (true) {
            try {
                val value = withTimeoutOrNull(timeoutMs) { block() }
                if (value == null) {
                    recordTimeoutCaught(label)
                    if (attempt < maxRetries) {
                        attempt += 1
                        val jitter = (baseBackoffMs * attempt) + Random.nextLong(60L, 240L)
                        delay(jitter)
                        continue
                    }
                    return onTimeoutFallback()
                }
                if (isRetryable(value) && attempt < maxRetries) {
                    attempt += 1
                    recordHealed("$label retry #$attempt")
                    val jitter = (baseBackoffMs * attempt) + Random.nextLong(60L, 220L)
                    delay(jitter)
                    continue
                }
                if (attempt > 0) recordHealed("$label recovered")
                return value
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (attempt < maxRetries) {
                    attempt += 1
                    val jitter = (baseBackoffMs * attempt) + Random.nextLong(80L, 280L)
                    delay(jitter)
                    continue
                }
                recordHealed("$label guarded")
                return onErrorFallback(t)
            }
        }
    }

    /**
     * Simulated Quantum Annealing optimization over candidate options.
     * Evaluates lower-energy states (higher score) with decaying temperature & tunneling acceptance.
     */
    fun annealSelect(options: List<Pair<String, Double>>, iterations: Int = 180): AnnealDecision {
        require(options.isNotEmpty()) { "Options cannot be empty" }
        if (options.size == 1) {
            val only = options.first()
            return AnnealDecision(only.first, -only.second, mapOf(only.first to 1.0), 1)
        }
        val energies = options.map { -it.second }
        var currentIdx = Random.nextInt(options.size)
        var bestIdx = currentIdx
        var bestEnergy = energies[currentIdx]
        val hits = DoubleArray(options.size)

        val steps = iterations.coerceIn(40, 600)
        for (step in 0 until steps) {
            val progress = step.toDouble() / steps.toDouble()
            val temp = (1.0 - progress).coerceAtLeast(0.04)
            // Transverse tunneling field decays slower early on to escape local minima
            val tunnelingField = 0.35 * (1.0 - progress * 0.85)
            val candidateIdx = Random.nextInt(options.size)
            val deltaE = energies[candidateIdx] - energies[currentIdx]
            val acceptProb = if (deltaE <= 0.0) {
                1.0
            } else {
                (exp(-deltaE / (temp + 0.05)) + tunnelingField * exp(-deltaE * 1.4)).coerceIn(0.0, 1.0)
            }
            if (Random.nextDouble() < acceptProb) {
                currentIdx = candidateIdx
                if (energies[currentIdx] < bestEnergy) {
                    bestIdx = currentIdx
                    bestEnergy = energies[currentIdx]
                }
            }
            hits[currentIdx] += 1.0
        }

        val totalHits = hits.sum().coerceAtLeast(1.0)
        val dist = linkedMapOf<String, Double>()
        options.forEachIndexed { idx, pair ->
            dist[pair.first] = ((hits[idx] / totalHits) * 1000.0).roundToInt() / 10.0
        }
        val winner = options[bestIdx].first
        lastAnnealResult = "$winner (${dist[winner]}%)"
        publishTelemetry(nodes.keys.toList())
        return AnnealDecision(winner, bestEnergy, dist, steps)
    }

    /**
     * Resets all tripped circuit breakers & phase errors, restoring maximum coherence.
     */
    fun selfHealReset(): Int {
        var resetCount = 0
        nodes.values.forEach { n ->
            synchronized(n) {
                if (n.consecutiveErrors > 0 || n.cooldownUntilMs > 0L || n.phaseRad > 0.1) {
                    resetCount += 1
                }
                n.amplitude = 1.0
                n.phaseRad = 0.0
                n.consecutiveErrors = 0
                n.cooldownUntilMs = 0L
                n.lastError = ""
            }
        }
        AuraBrainCore.clearFinished()
        totalHealed += 1
        lastEvent = if (resetCount > 0) "Self-Heal: $resetCount circuit breakers reset" else "Self-Heal: all circuits already coherent"
        publishTelemetry(nodes.keys.toList())
        return resetCount
    }

    fun snapshot(configured: List<LlmProviderMode> = nodes.keys.toList()): QuantumTelemetry {
        publishTelemetry(configured)
        return _telemetry.value
    }

    private fun publishTelemetry(trackedModes: List<LlmProviderMode>, now: Long = System.currentTimeMillis()) {
        val allModes = (trackedModes + nodes.keys).distinct()
        val rawWeights = allModes.map { mode ->
            val n = nodeFor(mode)
            val eff = effectiveAmplitude(n, now)
            mode to (eff * eff)
        }
        val weightSum = rawWeights.sumOf { it.second }.coerceAtLeast(1e-6)
        val states = rawWeights.map { (mode, w) ->
            val n = nodeFor(mode)
            ProviderAmplitude(
                mode = mode,
                amplitude = ((n.amplitude * 100.0).roundToInt()) / 100.0,
                phaseRad = ((n.phaseRad * 100.0).roundToInt()) / 100.0,
                bornProbability = ((w / weightSum) * 1000.0).roundToInt() / 10.0,
                avgLatencyMs = n.avgLatencyMs,
                successCount = n.successCount,
                errorCount = n.errorCount,
                consecutiveErrors = n.consecutiveErrors,
                circuitOpen = now < n.cooldownUntilMs,
                lastError = n.lastError
            )
        }.sortedByDescending { it.bornProbability }

        val coherence = if (states.isEmpty()) {
            100
        } else {
            val avgPhaseHealth = states.map { cos(it.phaseRad * 0.5).coerceAtLeast(0.0) }.average()
            val openRatio = states.count { it.circuitOpen }.toDouble() / states.size.toDouble()
            ((avgPhaseHealth * 75.0) + ((1.0 - openRatio) * 25.0)).roundToInt().coerceIn(5, 100)
        }

        _telemetry.value = QuantumTelemetry(
            coherencePercent = coherence,
            providerStates = states,
            totalSuccesses = totalSuccesses,
            totalHealed = totalHealed,
            totalFailovers = totalFailovers,
            totalTimeoutsCaught = totalTimeoutsCaught,
            totalLoopsBroken = totalLoopsBroken,
            lastEvent = lastEvent,
            lastAnnealResult = lastAnnealResult
        )
    }
}
