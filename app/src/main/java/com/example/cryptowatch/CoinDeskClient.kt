package com.example.cryptowatch

import androidx.annotation.StringRes
import androidx.core.net.toUri
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class CoinDeskClient(private val apiKey: String) {
    class QuoteException(@param:StringRes val messageId: Int) : Exception()

    fun fetch(pair: CurrencyPair): Quote {
        val url = "https://min-api.cryptocompare.com/data/price".toUri().buildUpon()
            .appendQueryParameter("fsym", pair.crypto)
            .appendQueryParameter("tsyms", pair.fiat)
            .build()
        val connection = URL(url.toString()).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            if (apiKey.isNotEmpty()) {
                connection.setRequestProperty("Authorization", "Apikey $apiKey")
            }

            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN ->
                    throw QuoteException(R.string.error_api_key)
                429 -> throw QuoteException(R.string.error_rate_limit)
                else -> throw QuoteException(R.string.error_service)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val response = try {
                JSONObject(body)
            } catch (_: JSONException) {
                throw QuoteException(R.string.error_service)
            }
            if (response.optString("Response") == "Error") {
                val message = response.optString("Message")
                val messageId = when {
                    message.contains("rate limit", ignoreCase = true) -> R.string.error_rate_limit
                    message.contains("api key", ignoreCase = true) -> R.string.error_api_key
                    else -> R.string.error_quote
                }
                throw QuoteException(messageId)
            }
            val price = response.optString(pair.fiat).toBigDecimalOrNull()
                ?.takeIf { it.signum() > 0 } ?: throw QuoteException(R.string.error_quote)
            return Quote(pair, price, System.currentTimeMillis())
        } finally {
            connection.disconnect()
        }
    }
}
