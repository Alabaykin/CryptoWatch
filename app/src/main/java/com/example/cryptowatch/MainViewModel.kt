package com.example.cryptowatch

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class MainViewModel(application: Application) : AndroidViewModel(application) {
    data class UiState(
        val pair: CurrencyPair = CurrencyPair("ETH", "USD"),
        val history: List<Quote> = emptyList(),
        val loading: Boolean = false,
        val intervalSeconds: Int? = null,
        @param:StringRes val error: Int? = null
    ) {
        val currentQuote: Quote? get() = history.firstOrNull { it.pair == pair }
    }

    private val client = CoinDeskClient(BuildConfig.COINDESK_API_KEY)
    private val mutableState = MutableStateFlow(UiState())
    val state = mutableState.asStateFlow()
    private var screenVisible = false
    private var timer: Job? = null

    private val historyLoad = viewModelScope.launch {
        try {
            val quotes = withContext(Dispatchers.IO) {
                QuoteHistory(application).use { it.load() }
            }
            mutableState.update { it.copy(history = quotes) }
        } catch (_: SQLiteException) {
            mutableState.update { it.copy(error = R.string.error_history) }
        }
    }

    fun selectPair(pair: CurrencyPair) {
        mutableState.update {
            if (it.pair == pair) it else it.copy(pair = pair, error = null)
        }
    }

    fun refresh() {
        val snapshot = state.value
        if (snapshot.loading) return
        mutableState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            historyLoad.join()
            try {
                val quote = withContext(Dispatchers.IO) {
                    val loaded = client.fetch(snapshot.pair)
                    QuoteHistory(getApplication()).use { it.save(loaded) }
                    loaded
                }
                mutableState.update { it.copy(history = listOf(quote) + it.history, error = null) }
            } catch (error: CoinDeskClient.QuoteException) {
                showRefreshError(snapshot.pair, error.messageId)
            } catch (_: IOException) {
                showRefreshError(snapshot.pair, R.string.error_connection)
            } catch (_: SQLiteException) {
                showRefreshError(snapshot.pair, R.string.error_history)
            } finally {
                mutableState.update { it.copy(loading = false) }
            }
        }
    }

    fun setInterval(seconds: Int?) {
        mutableState.update { it.copy(intervalSeconds = seconds) }
        restartTimer()
    }

    fun setScreenVisible(visible: Boolean) {
        screenVisible = visible
        restartTimer()
    }

    private fun restartTimer() {
        timer?.cancel()
        timer = null
        val seconds = state.value.intervalSeconds ?: return
        if (!screenVisible) return
        timer = viewModelScope.launch {
            while (isActive) {
                delay(seconds * 1_000L)
                refresh()
            }
        }
    }

    private fun showRefreshError(pair: CurrencyPair, @StringRes message: Int) {
        mutableState.update { if (it.pair == pair) it.copy(error = message) else it }
    }
}
