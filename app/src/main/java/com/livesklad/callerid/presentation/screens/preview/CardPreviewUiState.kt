package com.livesklad.callerid.presentation.screens.preview

import com.livesklad.callerid.settings.CardDisplayOptions

data class CardPreviewUiState(
    val cardVerticalFraction: Float = 0f,
    val options: CardDisplayOptions = CardDisplayOptions()
)
