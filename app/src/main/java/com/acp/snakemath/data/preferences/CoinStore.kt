package com.acp.snakemath.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.acp.snakemath.core.model.ShopKind
import kotlinx.coroutines.flow.first

private val COINS = intPreferencesKey("coins")

private fun ownedKey(kind: ShopKind) = when (kind) {
    ShopKind.SNAKE -> stringSetPreferencesKey("owned_snakes")
    ShopKind.BOARD -> stringSetPreferencesKey("owned_boards")
}

private fun inUseKey(kind: ShopKind) = when (kind) {
    ShopKind.SNAKE -> stringPreferencesKey("snake_in_use")
    ShopKind.BOARD -> stringPreferencesKey("board_in_use")
}

/**
 * The wallet as the file holds it. The ids are kept as they are, including any that this version of the app
 * does not know, so that writing does not throw them away.
 */
data class SavedWallet(
    val coins: Int = 0,
    val owned: Map<ShopKind, Set<String>> = emptyMap(),
    val inUse: Map<ShopKind, String> = emptyMap(),
)

/**
 * Shares the best scores' store, so it only ever touches its own keys. [startCoins] is what a wallet that was
 * never saved holds: 0, except in a test APK built to try the shop.
 */
class CoinStore(private val preferences: DataStore<Preferences>, private val startCoins: Int = 0) {
    suspend fun read(): SavedWallet {
        val saved = preferences.data.first()
        return SavedWallet(
            coins = saved[COINS] ?: startCoins,
            owned = ShopKind.entries.mapNotNull { kind -> saved[ownedKey(kind)]?.let { kind to it } }.toMap(),
            inUse = ShopKind.entries.mapNotNull { kind -> saved[inUseKey(kind)]?.let { kind to it } }.toMap(),
        )
    }

    /**
     * Writes the whole wallet in one edit, never amounts to add, so that writing twice is harmless and
     * coins are never taken without the thing they paid for.
     */
    suspend fun write(wallet: SavedWallet) {
        preferences.edit { saved ->
            saved[COINS] = wallet.coins
            wallet.owned.forEach { (kind, ids) -> saved[ownedKey(kind)] = ids }
            wallet.inUse.forEach { (kind, id) -> saved[inUseKey(kind)] = id }
        }
    }
}
