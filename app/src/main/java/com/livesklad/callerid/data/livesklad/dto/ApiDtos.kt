package com.livesklad.callerid.data.livesklad.dto

import kotlinx.serialization.Serializable

interface QuotaAware {
    val remainRequest: Int?
    val expireDate: String?
}

@Serializable
data class AuthResponse(
    val token: String,
    val ttl: Int? = null,
    override val remainRequest: Int? = null,
    override val expireDate: String? = null
) : QuotaAware

@Serializable
data class ApiErrorEnvelope(
    val error: ApiErrorDto? = null,
    val statusCode: Int? = null,
    val name: String? = null,
    val message: String? = null,
    val expireDate: String? = null
)

@Serializable
data class ApiErrorDto(
    val statusCode: Int? = null,
    val name: String? = null,
    val message: String? = null,
    val expireDate: String? = null
)

@Serializable
data class CounteragentListResponse(
    val data: List<CounteragentDto> = emptyList(),
    val total: Int? = null,
    val page: Int? = null,
    val pageSize: Int? = null,
    override val remainRequest: Int? = null,
    override val expireDate: String? = null
) : QuotaAware

@Serializable
data class CounteragentDto(
    val id: String,
    val name: String? = null,
    val phones: List<String> = emptyList(),
    val isVisible: Boolean? = null,
    val rating: Int? = null,
    val typeCounteragent: TypeCounteragentDto? = null
)

@Serializable
data class TypeCounteragentDto(
    val id: String? = null,
    val name: String? = null
)

@Serializable
data class OrdersResponse(
    val data: List<OrderDto> = emptyList(),
    val total: Int? = null,
    val page: Int? = null,
    val pageSize: Int? = null,
    override val remainRequest: Int? = null,
    override val expireDate: String? = null
) : QuotaAware

@Serializable
data class OrderDto(
    val id: String,
    val number: String? = null,
    val dateCreate: String? = null,
    val device: String? = null,
    val typeDevice: String? = null,
    val sn: String? = null,
    val problem: List<String> = emptyList(),
    val status: OrderStatusDto? = null,
    val summ: OrderSummDto? = null,
    val cash: OrderCashDto? = null,
    val counteragent: OrderCounteragentDto? = null,
    val shop: OrderShopDto? = null,
    val manager: OrderManagerDto? = null,
    val isUrgent: Boolean? = null,
    val approximatePrice: String? = null,
    val isVisible: Boolean? = null,
    val dateClose: String? = null
)

@Serializable
data class OrderManagerDto(
    val id: String? = null,
    val name: String? = null
)

@Serializable
data class OrderStatusDto(
    val id: String? = null,
    val name: String? = null,
    val type: String? = null,
    val color: String? = null
)

@Serializable
data class OrderSummDto(
    val price: Double? = null,
    val soldPrice: Double? = null
)

@Serializable
data class OrderCashDto(
    val summ: Double? = null
)

@Serializable
data class OrderCounteragentDto(
    val id: String? = null,
    val name: String? = null,
    val phones: List<String> = emptyList(),
    val rating: Int? = null
)

@Serializable
data class OrderShopDto(
    val id: String? = null,
    val name: String? = null,
    val color: String? = null
)

@Serializable
data class StatusesResponse(
    val data: Map<String, StatusGroupDto> = emptyMap(),
    override val remainRequest: Int? = null,
    override val expireDate: String? = null
) : QuotaAware

@Serializable
data class StatusGroupDto(
    val description: String? = null,
    val color: String? = null,
    val elements: List<StatusElementDto> = emptyList()
)

@Serializable
data class StatusElementDto(
    val id: String,
    val name: String? = null,
    val color: String? = null,
    val sort: Int? = null,
    val isPayRequired: Boolean? = null
)

@Serializable
data class ShopsResponse(
    val data: List<ShopDto> = emptyList(),
    override val remainRequest: Int? = null,
    override val expireDate: String? = null
) : QuotaAware

@Serializable
data class ShopDto(
    val id: String,
    val name: String? = null,
    val color: String? = null
)
