package dev.chungjungsoo.gptmobile.presentation.ui.setting

import dev.chungjungsoo.gptmobile.data.network.DeepSeekBalance
import dev.chungjungsoo.gptmobile.data.network.DeepSeekBalanceClient
import dev.chungjungsoo.gptmobile.data.repository.DeepSeekBalanceStore
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DeepSeekBalanceError { NO_KEY, REQUEST_FAILED, SAVE_FAILED }

data class DeepSeekBalanceState(
    val balances: List<DeepSeekBalance>? = null,
    val isRefreshing: Boolean = false,
    val error: DeepSeekBalanceError? = null
)

/** One controller belongs to one settings screen; selection always refers to a saved profile key. */
class DeepSeekBalanceController @Inject constructor(
    private val client: DeepSeekBalanceClient,
    private val store: DeepSeekBalanceStore
) {
    private data class Selection(val uid: String, val token: String?)

    private val _state = MutableStateFlow(DeepSeekBalanceState())
    val state = _state.asStateFlow()
    private var selection: Selection? = null
    private var generation = 0
    private var loadJob: Job? = null
    private var refreshJob: Job? = null

    fun selectProfile(scope: CoroutineScope, uid: String, token: String?) {
        val next = Selection(uid, token?.takeUnless { it.isBlank() })
        if (next == selection) return
        generation++
        val selectedGeneration = generation
        loadJob?.cancel()
        refreshJob?.cancel()
        selection = next
        _state.value = DeepSeekBalanceState()
        val savedToken = next.token ?: return
        loadJob = scope.launch {
            val balances = try {
                store.read(uid, savedToken)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            if (generation == selectedGeneration && balances != null) {
                _state.update { it.copy(balances = balances) }
            }
        }
    }

    fun refresh(scope: CoroutineScope, isStillCurrent: suspend (String, String) -> Boolean = { _, _ -> true }) {
        if (_state.value.isRefreshing) return
        val selected = selection
        val token = selected?.token
        if (selected == null || token == null) {
            _state.update { it.copy(error = DeepSeekBalanceError.NO_KEY) }
            return
        }
        val selectedGeneration = generation
        _state.update { it.copy(isRefreshing = true, error = null) }
        refreshJob = scope.launch {
            try {
                // Load the last successful value before a new request can fail.
                loadJob?.join()
                val balances = client.fetch(token)
                if (generation != selectedGeneration) return@launch
                if (!isStillCurrent(selected.uid, token) || generation != selectedGeneration) return@launch
                _state.update { it.copy(balances = balances) }
                try {
                    store.save(selected.uid, token, balances)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (generation == selectedGeneration) {
                        _state.update { it.copy(error = DeepSeekBalanceError.SAVE_FAILED) }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (generation == selectedGeneration) {
                    val stillCurrent = try {
                        isStillCurrent(selected.uid, token)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        true
                    }
                    if (stillCurrent && generation == selectedGeneration) {
                        _state.update { it.copy(error = DeepSeekBalanceError.REQUEST_FAILED) }
                    }
                }
            } finally {
                if (generation == selectedGeneration) {
                    _state.update { it.copy(isRefreshing = false) }
                }
            }
        }
    }

    fun reportRequestFailed() {
        _state.update { it.copy(isRefreshing = false, error = DeepSeekBalanceError.REQUEST_FAILED) }
    }

    fun clearSelection() {
        generation++
        loadJob?.cancel()
        refreshJob?.cancel()
        selection = null
        _state.value = DeepSeekBalanceState()
    }

    suspend fun deleteSavedBalances(uid: String) = store.delete(uid)
}
