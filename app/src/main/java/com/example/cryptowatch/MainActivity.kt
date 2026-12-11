package com.example.cryptowatch

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Spinner
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.cryptowatch.databinding.ActivityMainBinding
import com.example.cryptowatch.databinding.QuoteHeaderBinding
import com.example.cryptowatch.databinding.QuoteRowBinding
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var header: QuoteHeaderBinding
    private val priceFormat = NumberFormat.getNumberInstance()
    private val dateFormat = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val padding = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            view.setPadding(padding.left, padding.top, padding.right, padding.bottom)
            insets
        }

        header = QuoteHeaderBinding.inflate(layoutInflater, binding.history, false)
        binding.history.itemsCanFocus = true
        binding.history.addHeaderView(header.root, null, false)
        val historyAdapter = HistoryAdapter(layoutInflater)
        binding.history.adapter = historyAdapter

        val pair = viewModel.state.value.pair
        header.crypto.setSymbols(listOf("ETH", "BTC", "SOL", "XRP", "ADA", "DOGE"), pair.crypto)
        header.fiat.setSymbols(listOf("USD", "EUR", "JPY", "GBP"), pair.fiat)
        val selectionListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                viewModel.selectPair(
                    CurrencyPair(header.crypto.selectedItem as String, header.fiat.selectedItem as String)
                )
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }
        header.crypto.onItemSelectedListener = selectionListener
        header.fiat.onItemSelectedListener = selectionListener

        val interval = viewModel.state.value.intervalSeconds?.toString()
            ?: savedInstanceState?.getString(INTERVAL_DRAFT)
        interval?.let { header.intervalSeconds.setText(it) }
        header.refresh.setOnClickListener { viewModel.refresh() }
        header.toggleTimer.setOnClickListener { toggleTimer() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    render(state)
                    historyAdapter.submit(state.history)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setScreenVisible(true)
    }

    override fun onStop() {
        viewModel.setScreenVisible(false)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(INTERVAL_DRAFT, header.intervalSeconds.text.toString())
        super.onSaveInstanceState(outState)
    }

    private fun Spinner.setSymbols(symbols: List<String>, selected: String) {
        adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, symbols).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        setSelection(symbols.indexOf(selected))
    }

    private fun toggleTimer() {
        if (viewModel.state.value.intervalSeconds != null) {
            viewModel.setInterval(null)
            return
        }
        val seconds = header.intervalSeconds.text.toString().toIntOrNull()
        if (seconds == null || seconds <= 0) {
            header.intervalField.error = getString(R.string.invalid_interval)
            return
        }
        header.intervalField.error = null
        header.intervalSeconds.clearFocus()
        WindowInsetsControllerCompat(window, header.root).hide(WindowInsetsCompat.Type.ime())
        viewModel.setInterval(seconds)
    }

    private fun render(state: MainViewModel.UiState) {
        header.currentPrice.text = state.currentQuote?.let(::formatQuote)
            ?: getText(R.string.price_unavailable)
        header.refresh.isEnabled = !state.loading
        header.refresh.setText(if (state.loading) R.string.loading_quote else R.string.refresh_quote)
        header.errorMessage.text = state.error?.let { getText(it) }
        header.errorMessage.isVisible = state.error != null
        header.emptyHistory.isVisible = state.history.isEmpty()
        val timerEnabled = state.intervalSeconds != null
        header.intervalField.isEnabled = !timerEnabled
        header.toggleTimer.setText(if (timerEnabled) R.string.stop_timer else R.string.start_timer)
    }

    private fun formatQuote(quote: Quote): String {
        priceFormat.maximumFractionDigits = quote.price.stripTrailingZeros().scale().coerceAtLeast(0)
        return getString(
            R.string.quote_value, quote.pair.crypto, priceFormat.format(quote.price), quote.pair.fiat
        )
    }

    private inner class HistoryAdapter(private val inflater: LayoutInflater) : BaseAdapter() {
        private var quotes = emptyList<Quote>()

        fun submit(history: List<Quote>) {
            if (quotes === history) return
            quotes = history
            notifyDataSetChanged()
        }

        override fun getCount() = quotes.size
        override fun getItem(position: Int) = quotes[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun isEnabled(position: Int) = false

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = if (convertView == null) QuoteRowBinding.inflate(inflater, parent, false)
                else QuoteRowBinding.bind(convertView)
            val quote = getItem(position)
            row.quoteValue.text = formatQuote(quote)
            row.quoteTime.text = dateFormat.format(Date(quote.timestamp))
            return row.root
        }
    }

    private companion object {
        const val INTERVAL_DRAFT = "intervalDraft"
    }
}
