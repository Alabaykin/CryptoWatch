package com.example.cryptowatch

import java.math.BigDecimal

data class CurrencyPair(val crypto: String, val fiat: String)

data class Quote(val pair: CurrencyPair, val price: BigDecimal, val timestamp: Long)
