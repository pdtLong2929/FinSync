package com.finsync.mobile.ui.notifications

import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.NotificationDestinationDto
import com.finsync.mobile.data.remote.NotificationPageDto

class NotificationRepository(private val api: FinSyncApi = ApiClient.api) {
    suspend fun list(cursor: String? = null): NotificationPageDto =
        api.getNotifications(cursor = cursor)

    suspend fun markRead(notificationId: String) {
        api.markNotificationRead(notificationId)
    }

    suspend fun resolveDestination(notificationId: String): NotificationDestinationDto {
        val base = api.getNotificationDestination(notificationId)
        if (base.kind != "NONE") return base
        val groupDest = runCatching { api.getGroupNotificationDestination(notificationId) }.getOrNull()
        return if (groupDest != null && groupDest.kind == "GROUP_BALANCES" && !groupDest.groupId.isNullOrBlank()) {
            NotificationDestinationDto(kind = "GROUP_BALANCES", groupId = groupDest.groupId)
        } else {
            base
        }
    }
}
