package com.livesklad.callerid.presentation.screens.test

import com.livesklad.callerid.domain.model.LookupResult

data class TestLookupUiState(
    val number: String = "",
    val isSearching: Boolean = false,
    val result: LookupResult? = null,
    val error: String? = null,
    val normalizedNumber: String? = null
)
