package com.livesklad.callerid.domain.model

data class Customer(
    val id: String,
    val name: String,
    val phones: List<String>,
    val rating: Int?
)
