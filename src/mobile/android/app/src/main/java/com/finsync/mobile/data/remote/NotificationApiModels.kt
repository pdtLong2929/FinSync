package com.finsync.mobile.data.remote

data class NotificationItemDto(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val budgetId: String? = null,
    val readAt: String? = null,
    val createdAt: String,
)

data class NotificationPageDto(
    val items: List<NotificationItemDto> = emptyList(),
    val page: PageInfoDto? = null,
)

data class NotificationDestinationDto(
    val kind: String,
    val budgetId: String? = null,
    val currency: String? = null,
    val groupId: String? = null,
)
