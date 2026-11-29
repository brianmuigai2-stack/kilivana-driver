package com.example.kilivana_driver.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SellerWallet(
    val id: Long = 0L,
    val sellerId: Long = 0L,
    val sellerType: String? = null,
    val pendingBalance: Double = 0.0,
    val availableBalance: Double = 0.0,
    val processingBalance: Double = 0.0,
    val totalPaid: Double = 0.0,
    val totalEarned: Double = 0.0,
    val status: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Serializable
data class WalletSummary(
    val pendingBalance: Double = 0.0,
    val availableBalance: Double = 0.0,
    val processingBalance: Double = 0.0,
    val totalBalance: Double = 0.0,
    val totalPaid: Double = 0.0,
    val totalEarned: Double = 0.0,
    val status: String? = null,
    val transactionCount: Int = 0
)

@Serializable
data class WalletTransaction(
    val id: Long = 0L,
    val walletId: Long = 0L,
    val sellerId: Long = 0L,
    val orderId: Long = 0L,
    val sellerFulfilmentId: Long = 0L,
    val transactionType: String? = null,
    val amount: Double = 0.0,
    val status: String? = null,
    val reference: String? = null,
    val description: String? = null,
    val balanceAfter: Double = 0.0,
    val pendingBalanceAfter: Double = 0.0,
    val availableBalanceAfter: Double = 0.0,
    val processingBalanceAfter: Double = 0.0,
    val createdAt: String = ""
)

@Serializable
data class SellerPayoutAccount(
    val id: Long = 0L,
    val sellerId: Long = 0L,
    val payoutMethod: String? = null,
    val accountName: String? = null,
    val mpesaPhone: String? = null,
    val maskedMpesaPhone: String? = null,
    val bankName: String? = null,
    val bankAccountNumber: String? = null,
    val maskedBankAccount: String? = null,
    val verificationStatus: String? = null,
    val verifiedAt: String? = null,
    val verificationReference: String? = null,
    val notes: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val default: Boolean = false
)

@Serializable
data class SellerPayout(
    val id: Long = 0L,
    val sellerId: Long = 0L,
    val walletId: Long = 0L,
    val payoutAccountId: Long = 0L,
    val amount: Double = 0.0,
    val payoutMethod: String? = null,
    val destinationSnapshot: String? = null,
    val status: String? = null,
    val reference: String? = null,
    val approvedBy: Long = 0L,
    val approvedAt: String? = null,
    val rejectionReason: String? = null,
    val providerReference: String? = null,
    val providerResultCode: Int = 0,
    val providerResultDesc: String? = null,
    val mpesaReceiptNumber: String? = null,
    val paidAt: String? = null,
    val attemptCount: Int = 0,
    val lastAttemptAt: String? = null,
    val idempotencyKey: String? = null,
    val notes: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)