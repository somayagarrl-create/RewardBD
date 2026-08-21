package com.example.domain.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.NotificationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class NotificationRepository(private val database: AppDatabase) {
    fun getNotificationsFlow(userId: String): Flow<List<NotificationEntity>> =
        database.notificationDao().getNotificationsFlow(userId)

    fun getUnreadCountFlow(userId: String): Flow<Int> =
        database.notificationDao().getUnreadCountFlow(userId)

    suspend fun markAllAsRead(userId: String) = withContext(Dispatchers.IO) {
        database.notificationDao().markAllAsRead(userId)
    }

    suspend fun clearAll(userId: String) = withContext(Dispatchers.IO) {
        database.notificationDao().clearUserNotifications(userId)
    }

    companion object {
        @Volatile
        private var INSTANCE: NotificationRepository? = null

        fun getInstance(context: Context): NotificationRepository {
            return INSTANCE ?: synchronized(this) {
                val db = AppDatabase.getInstance(context)
                val instance = NotificationRepository(db)
                INSTANCE = instance
                instance
            }
        }
    }
}
