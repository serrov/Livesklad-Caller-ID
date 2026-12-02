package com.livesklad.callerid.data.livesklad.mapper

import com.livesklad.callerid.data.livesklad.dto.StatusesResponse

data class StatusCatalog(
    val closedIds: Set<String>,
    val closedNames: Set<String>,
    val activeIds: List<String>
) {
    fun isClosed(id: String?, name: String?): Boolean {
        if (id != null && id in closedIds) return true
        if (name != null && name in closedNames) return true
        return false
    }

    companion object {
        val DEFAULT_CLOSED_NAMES = setOf(
            "Выдан",
            "Отказ клиента от заказа",
            "Утилизирован"
        )

        fun from(response: StatusesResponse): StatusCatalog {
            val all = response.data.flatMap { (group, value) ->
                value.elements.map { element -> group to element }
            }

            val closed = all.filter { (group, element) ->
                element.name in DEFAULT_CLOSED_NAMES || group == "closed"
            }

            val closedIds = closed.map { it.second.id }.toSet()
            val closedNames = closed.mapNotNull { it.second.name }
                .toSet()
                .ifEmpty { DEFAULT_CLOSED_NAMES }
            val activeIds = all
                .filter { it.second.id !in closedIds }
                .map { it.second.id }

            return StatusCatalog(
                closedIds = closedIds,
                closedNames = closedNames,
                activeIds = activeIds
            )
        }

        fun fallback(): StatusCatalog = StatusCatalog(
            closedIds = emptySet(),
            closedNames = DEFAULT_CLOSED_NAMES,
            activeIds = emptyList()
        )
    }
}
