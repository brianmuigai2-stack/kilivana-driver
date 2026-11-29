package com.example.kilivana_driver.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Shipment(
    val id: Long = 0L,
    val jobId: Long = 0L,
    val orderId: Long = 0L,
    val driverId: Long = 0L,
    val status: String? = null,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Serializable
data class SettlementAllocation(
    val recipientUserId: Long = 0L,
    val amount: Double = 0.0,
    val ledgerJournalEntryId: Long? = null
)

@Serializable
data class Settlement(
    val id: Long = 0L,
    val shipmentId: Long = 0L,
    val status: String? = null,
    val allocations: List<SettlementAllocation> = emptyList(),
    val createdAt: String = "",
    val updatedAt: String = ""
)