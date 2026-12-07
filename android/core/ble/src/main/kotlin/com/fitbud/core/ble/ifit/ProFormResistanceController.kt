package com.fitbud.core.ble.ifit

import com.fitbud.core.ble.proform.ProFormRxResult
import com.fitbud.core.ble.proform.ProFormSportRlCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

sealed interface IfitControllerState {
    data object Idle : IfitControllerState

    data object Initializing : IfitControllerState

    data object Ready : IfitControllerState

    data class ReadOnlyUnauthorized(
        val reason: String,
    ) : IfitControllerState

    data class Error(
        val message: String,
    ) : IfitControllerState
}

/**
 * Finite-state iFIT command controller handling `0x81..0x95` discovery, automatic
 * `0x90` activation profile negotiation (`DEFAULT`, `SPORT_RL`, `ROWER_750R`, or custom key),
 * `ReadOnlyUnauthorized` graceful fallback, `250 ms` coalescing, and `[1..24]` clamping.
 */
class ProFormResistanceController(
    private val commandQueue: BleCommandQueue,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val handshakeStepDelayMs: Long = IfitRowerFrameProvider.DEFAULT_HANDSHAKE_STEP_DELAY_MS,
    private val resistanceRxWaitMs: Long = DEFAULT_RESISTANCE_RX_WAIT_MS,
) {
    private val mutableState = MutableStateFlow<IfitControllerState>(IfitControllerState.Idle)
    val state: StateFlow<IfitControllerState> = mutableState.asStateFlow()

    private val mutableActiveProfile = MutableStateFlow(ProFormRowerProfile.SPORT_RL)
    val activeProfile: StateFlow<ProFormRowerProfile> = mutableActiveProfile.asStateFlow()

    private val requestGeneration = AtomicLong(0L)

    @Volatile
    private var customActivationHex: String? = null

    fun setCustomActivationCode(hex: String?) {
        customActivationHex = hex?.takeIf { it.isNotBlank() }
    }

    suspend fun initializeHandshake(): Result<Unit> {
        mutableState.value = IfitControllerState.Initializing
        return runCatching {
            for (step in IfitRowerFrameProvider.discoveryHandshakeSteps()) {
                enqueueStep(step).getOrThrow()
            }
            val negotiation = negotiateEnableProfile()
            val chosenProfile = negotiation.matchedProfile ?: ProFormRowerProfile.SPORT_RL
            mutableActiveProfile.value = chosenProfile
            for (step in IfitRowerFrameProvider.postEnableHandshakeSteps(chosenProfile)) {
                enqueueStep(step).getOrThrow()
            }
            mutableState.value =
                if (!negotiation.accepted && negotiation.sawExplicitRejection) {
                    IfitControllerState.ReadOnlyUnauthorized(READ_ONLY_REASON)
                } else {
                    IfitControllerState.Ready
                }
        }.onFailure { error ->
            if (error is CancellationException) {
                mutableState.value = IfitControllerState.Idle
                throw error
            }
            mutableState.value = IfitControllerState.Error(error.message ?: "iFIT handshake failed")
        }
    }

    suspend fun sendResistanceImmediate(level: Int): Result<ByteArray?> =
        if (mutableState.value !is IfitControllerState.Ready) {
            Result.failure(
                IllegalStateException(
                    "ProForm resistance unavailable in state=${mutableState.value}",
                ),
            )
        } else {
            val clamped = level.coerceIn(MIN_RESISTANCE, MAX_RESISTANCE)
            val frames = IfitFrameCodec.buildSetResistanceFrames(clamped, mutableActiveProfile.value)
            commandQueue.enqueueFramesAndAwaitRx(frames = frames, waitForRxMs = resistanceRxWaitMs)
        }

    suspend fun setResistance(level: Int): Result<Unit> {
        val currentState = mutableState.value
        val result: Result<Unit> =
            if (currentState !is IfitControllerState.Ready) {
                Result.failure(
                    IllegalStateException(
                        "ProForm resistance rejected in state=$currentState",
                    ),
                )
            } else {
                val myGeneration = requestGeneration.incrementAndGet()
                if (debounceMs > 0L) {
                    delay(debounceMs)
                }
                if (debounceMs > 0L && requestGeneration.get() != myGeneration) {
                    Result.success(Unit)
                } else {
                    sendResistanceImmediate(level).map { Unit }
                }
            }
        return result
    }

    suspend fun sendPollGroup(groupIndex: Int): Result<Unit> {
        val currentState = mutableState.value
        val canPoll =
            currentState is IfitControllerState.Ready ||
                currentState is IfitControllerState.ReadOnlyUnauthorized
        val groups = IfitRowerFrameProvider.pollCommands(mutableActiveProfile.value)
        return if (!canPoll || groupIndex !in groups.indices) {
            Result.failure(IllegalStateException("Cannot poll in state=$currentState index=$groupIndex"))
        } else {
            val rxWait = if (resistanceRxWaitMs > 0L) POLL_RX_WAIT_MS else 0L
            commandQueue.enqueueFrames(frames = groups[groupIndex], waitForRxMs = rxWait)
        }
    }

    fun onRxPacket(bytes: ByteArray) {
        commandQueue.onRxPacket(bytes)
    }

    fun onRxNotification() {
        commandQueue.onRxNotification()
    }

    fun reset() {
        requestGeneration.incrementAndGet()
        mutableState.value = IfitControllerState.Idle
        mutableActiveProfile.value = ProFormRowerProfile.SPORT_RL
    }

    private suspend fun enqueueStep(step: HandshakeFrameStep): Result<ByteArray?> =
        commandQueue.enqueueFramesAndAwaitRx(
            frames = step.frames,
            postFrameDelayMs = handshakeStepDelayMs,
            waitForRxMs = step.waitForRxMs,
        )

    private suspend fun negotiateEnableProfile(): EnableNegotiationOutcome {
        val candidates = buildEnableCandidates(customActivationHex)
        var outcome = EnableNegotiationOutcome(matchedProfile = null, accepted = false, sawExplicitRejection = false)
        var stopProbing = false
        for ((profile, step) in candidates) {
            if (!stopProbing) {
                val eof = enqueueStep(step).getOrThrow()
                val ack = eof?.let(ProFormSportRlCodec::decodeRx) as? ProFormRxResult.Ack
                when {
                    ack?.command == ProFormRxResult.Ack.CMD_ENABLE &&
                        ack.status == ProFormRxResult.Ack.STATUS_OK -> {
                        outcome = EnableNegotiationOutcome(profile, accepted = true, sawExplicitRejection = false)
                        stopProbing = true
                    }
                    ack?.command == ProFormRxResult.Ack.CMD_ENABLE &&
                        ack.status == ProFormRxResult.Ack.STATUS_REJECTED -> {
                        outcome = outcome.copy(sawExplicitRejection = true)
                    }
                    eof != null -> {
                        // Multi-fragment non-rejection 0x90 payload (e.g. FW 0.1.061 DEFAULT_ENABLE)
                        outcome = EnableNegotiationOutcome(profile, accepted = true, sawExplicitRejection = false)
                        stopProbing = true
                    }
                    else -> stopProbing = true
                }
            }
        }
        return outcome
    }

    private data class EnableNegotiationOutcome(
        val matchedProfile: ProFormRowerProfile?,
        val accepted: Boolean,
        val sawExplicitRejection: Boolean,
    )

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 250L
        const val DEFAULT_RESISTANCE_RX_WAIT_MS = 300L
        private const val POLL_RX_WAIT_MS = 250L
        private const val MIN_RESISTANCE = 1
        private const val MAX_RESISTANCE = 24
        private const val READ_ONLY_REASON =
            "Console rejected 0x90 activation (status=0x04) for built-in profiles"

        private fun buildEnableCandidates(customHex: String?): List<Pair<ProFormRowerProfile, HandshakeFrameStep>> {
            val list = mutableListOf<Pair<ProFormRowerProfile, HandshakeFrameStep>>()
            customHex?.let(IfitRowerFrameProvider::buildCustomEnableCommand)?.let { customStep ->
                list.add(ProFormRowerProfile.SPORT_RL to customStep)
            }
            list.add(ProFormRowerProfile.DEFAULT to IfitRowerFrameProvider.enableCommand(ProFormRowerProfile.DEFAULT))
            list.add(ProFormRowerProfile.SPORT_RL to IfitRowerFrameProvider.enableCommand(ProFormRowerProfile.SPORT_RL))
            list.add(
                ProFormRowerProfile.ROWER_750R to
                    IfitRowerFrameProvider.enableCommand(ProFormRowerProfile.ROWER_750R),
            )
            return list
        }
    }
}
