package com.example.data.local

import androidx.room.TypeConverter
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TaskType
import com.example.domain.model.TransactionStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.UserRole
import com.example.domain.model.WithdrawalStatus

class Converters {
    @TypeConverter
    fun fromUserRole(value: UserRole): String = value.name

    @TypeConverter
    fun toUserRole(value: String): UserRole = runCatching { UserRole.valueOf(value) }.getOrDefault(UserRole.USER)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.TASK_REWARD)

    @TypeConverter
    fun fromTransactionStatus(value: TransactionStatus): String = value.name

    @TypeConverter
    fun toTransactionStatus(value: String): TransactionStatus = runCatching { TransactionStatus.valueOf(value) }.getOrDefault(TransactionStatus.COMPLETED)

    @TypeConverter
    fun fromWithdrawalStatus(value: WithdrawalStatus): String = value.name

    @TypeConverter
    fun toWithdrawalStatus(value: String): WithdrawalStatus = runCatching { WithdrawalStatus.valueOf(value) }.getOrDefault(WithdrawalStatus.PENDING)

    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod = runCatching { PaymentMethod.valueOf(value) }.getOrDefault(PaymentMethod.BKASH)

    @TypeConverter
    fun fromTaskType(value: TaskType): String = value.name

    @TypeConverter
    fun toTaskType(value: String): TaskType = runCatching { TaskType.valueOf(value) }.getOrDefault(TaskType.DAILY)
}
