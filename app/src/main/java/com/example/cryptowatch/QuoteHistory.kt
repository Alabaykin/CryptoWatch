package com.example.cryptowatch

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal class QuoteHistory(context: Context) : SQLiteOpenHelper(context, "quotes.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE quotes (
                id INTEGER PRIMARY KEY,
                crypto TEXT NOT NULL,
                fiat TEXT NOT NULL,
                price TEXT NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun load(): List<Quote> = readableDatabase.rawQuery(
        "SELECT crypto, fiat, price, timestamp FROM quotes ORDER BY id DESC",
        null
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    Quote(
                        CurrencyPair(cursor.getString(0), cursor.getString(1)),
                        cursor.getString(2).toBigDecimal(),
                        cursor.getLong(3)
                    )
                )
            }
        }
    }

    fun save(quote: Quote) {
        val values = ContentValues().apply {
            put("crypto", quote.pair.crypto)
            put("fiat", quote.pair.fiat)
            put("price", quote.price.toPlainString())
            put("timestamp", quote.timestamp)
        }
        writableDatabase.insertOrThrow("quotes", null, values)
    }
}
