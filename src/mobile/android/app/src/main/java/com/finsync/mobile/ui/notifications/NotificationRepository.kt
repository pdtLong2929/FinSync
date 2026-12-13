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

    suspend fun resolveDestination(notificationId: String): NotificationDestinationDto =
        api.getNotificationDestination(notificationId)
}
