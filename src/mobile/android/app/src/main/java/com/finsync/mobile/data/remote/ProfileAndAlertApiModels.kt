package com.finsync.mobile.data.remote

data class UserProfileDto(
    val id: String,
    val email: String,
    val displayName: String? = null,
    val phoneNumber: String? = null,
    val defaultCurrency: String = "VND",
    val timeZone: String = "UTC",
    val hasAvatar: Boolean = false,
    val role: String = "USER",
    val status: String = "ACTIVE",
    val createdAt: String? = null,
)

data class UpdateProfileRequestDto(
    val displayName: String,
    val phoneNumber: String? = null,
    val defaultCurrency: String,
)

data class ChangePasswordRequestDto(
    val currentPassword: String,
    val newPassword: String,
)

data class DebtReminderRequestDto(
    val payerMemberId: Long,
    val receiverMemberId: Long,
)

data class DebtReminderResultDto(
    val created: Boolean,
    val groupId: String,
    val payerMemberId: String,
    val receiverMemberId: String,
    val amount: String,
    val currency: String,
    val message: String,
)

data class GroupNotificationDestinationDto(
    val kind: String,
    val groupId: String? = null,
    val groupName: String? = null,
)

data class BankAlertParseRequestDto(
    val source: String,
    val text: String,
)

data class BankAlertParseResponseDto(
    val accepted: Boolean,
    val reason: String,
    val source: String,
    val direction: String,
    val amount: String? = null,
    val currency: String? = null,
    val referenceCode: String? = null,
    val suggestedNote: String? = null,
)
