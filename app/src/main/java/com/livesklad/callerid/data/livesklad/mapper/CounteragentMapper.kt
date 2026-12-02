package com.livesklad.callerid.data.livesklad.mapper

import com.livesklad.callerid.data.livesklad.dto.CounteragentDto
import com.livesklad.callerid.domain.model.Customer
import com.livesklad.callerid.util.PhoneNumberNormalizer

fun CounteragentDto.toDomain(normalizer: PhoneNumberNormalizer): Customer {
    val displayPhones = phones.map { raw ->
        val normalized = normalizer.normalize(raw)
        normalized.national ?: raw
    }

    return Customer(
        id = id,
        name = name?.trim().orEmpty().ifBlank { "Без имени" },
        phones = displayPhones,
        rating = rating
    )
}
