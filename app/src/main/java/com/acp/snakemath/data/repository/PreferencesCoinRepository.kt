package com.acp.snakemath.data.repository

import com.acp.snakemath.core.model.ShopItem
import com.acp.snakemath.core.model.ShopKind
import com.acp.snakemath.data.preferences.CoinStore
import com.acp.snakemath.data.preferences.SavedWallet
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val RETRY_DELAYS_MILLIS = longArrayOf(1_000, 5_000, 30_000)

/**
 * The wallet is what the file held when it was first read, plus what has changed since launch: coins earned
 * and spent, things bought and things put in use. Each write puts that whole wallet in one edit, so a
 * repeated write, or one that failed after reaching the disk, cannot count a coin twice, and coins are never
 * taken without what they paid for. Nothing is written before the file has been read.
 */
class PreferencesCoinRepository(
    private val store: CoinStore,
    scope: CoroutineScope,
    private val onFailure: (IOException) -> Unit = {},
) : CoinRepository {
    /** The file as it was first read. Once [File.Read], it stays. */
    private val atLaunch = MutableStateFlow<File>(File.Loading)
    private val since = MutableStateFlow(Changes())

    /** What the file is known to hold. Only the writer uses it. */
    private var written = SavedWallet()

    override val state: StateFlow<CoinsState> = combine(atLaunch, since) { file, changes ->
        when (file) {
            File.Loading -> CoinsState.Loading
            File.Unreadable -> CoinsState.Unavailable
            is File.Read -> file.saved.with(changes).ready()
        }
    }.stateIn(scope, SharingStarted.Eagerly, CoinsState.Loading)

    init {
        // One writer: changes that arrive during a write are picked up by the next one.
        scope.launch { since.collect { save() } }
    }

    override fun add(coins: Int) {
        if (coins > 0) since.update { it.copy(coins = it.coins + coins) }
    }

    override fun buy(item: ShopItem) = change { wallet, changes ->
        if (wallet.owns(item) || wallet.total < item.price) changes
        else changes.copy(coins = changes.coins - item.price, bought = changes.bought + item)
    }

    override fun use(item: ShopItem) = change { wallet, changes ->
        if (wallet.owns(item)) changes.copy(chosen = changes.chosen + (item.kind to item)) else changes
    }

    /** Decides from the wallet and changes it in one atomic step. Nothing happens before the file is read. */
    private inline fun change(decide: (CoinsState.Ready, Changes) -> Changes) {
        val saved = (atLaunch.value as? File.Read)?.saved ?: return
        since.update { decide(saved.with(it).ready(), it) }
    }

    private suspend fun save() {
        var retries = 0
        while (true) {
            try {
                val saved = (atLaunch.value as? File.Read)?.saved ?: store.read().also {
                    written = it
                    atLaunch.value = File.Read(it)
                }
                val whole = saved.with(since.value)
                if (whole != written) {
                    store.write(whole)
                    written = whole
                }
                return
            } catch (failure: IOException) {
                onFailure(failure)
                if (atLaunch.value !is File.Read) atLaunch.value = File.Unreadable
                delay(RETRY_DELAYS_MILLIS.getOrNull(retries++) ?: return)
            }
        }
    }

    private sealed interface File {
        data object Loading : File
        data object Unreadable : File
        data class Read(val saved: SavedWallet) : File
    }

    /** What has happened since launch. [coins] is what was earned less what was spent. */
    private data class Changes(
        val coins: Int = 0,
        val bought: Set<ShopItem> = emptySet(),
        val chosen: Map<ShopKind, ShopItem> = emptyMap(),
    )

    private fun SavedWallet.with(changes: Changes) = SavedWallet(
        coins = coins + changes.coins,
        owned = changes.bought.fold(owned) { all, item -> all + (item.kind to all[item.kind].orEmpty() + item.id) },
        inUse = inUse + changes.chosen.mapValues { it.value.id },
    )

    /** The file's ids as things. An unknown id is left out, and one in use that is not owned is not used. */
    private fun SavedWallet.ready(): CoinsState.Ready {
        val bought = ShopKind.entries.flatMap { kind ->
            kind.items.filter { it.price > 0 && it.id in owned[kind].orEmpty() }
        }.toSet()
        val chosen = ShopKind.entries.mapNotNull { kind ->
            bought.firstOrNull { it.kind == kind && it.id == inUse[kind] }?.let { kind to it }
        }.toMap()
        return CoinsState.Ready(coins, bought, chosen)
    }
}
