package com.acp.snakemath.feature.home

/** While loading, the number is left blank instead of showing a dash. */
data class HomeUiState(val classicBest: Int? = null, val mdasBest: Int? = null, val loading: Boolean = false,
    val coins: Int? = null, val coinsLoading: Boolean = false)
