package com.example.domain.model

enum class UserRole {
    USER,
    ADMIN
}

enum class TransactionType {
    VIDEO_REWARD,
    ADMOB_REWARD,
    DAILY_CHECKIN,
    TASK_REWARD,
    REFERRAL_REWARD,
    WITHDRAWAL_RESERVED,
    WITHDRAWAL_COMPLETED,
    WITHDRAWAL_REJECTED,
    ADMIN_ADJUSTMENT
}

enum class TransactionStatus {
    PENDING,
    COMPLETED,
    REJECTED,
    CANCELLED
}

enum class WithdrawalStatus {
    PENDING,
    UNDER_REVIEW,
    APPROVED,
    REJECTED,
    PAID,
    CANCELLED
}

enum class PaymentMethod(val displayName: String, val brandColorHex: Long) {
    BKASH("bKash", 0xFFE2136E),
    NAGAD("Nagad", 0xFFF7941D)
}

enum class TaskType {
    DAILY,
    VISIT_AND_RETURN,
    PROMOTIONAL,
    APP_INTERACTION,
    SURVEY
}

enum class FraudSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}
