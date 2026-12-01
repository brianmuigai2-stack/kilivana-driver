package com.example.kilivana_driver.data.model

fun Shipment.toJob(): Job {
    val pickupStop = stops.firstOrNull()
    val deliveryStop = stops.lastOrNull() ?: stops.firstOrNull()
    val cargo = items.mapNotNull { it.productName }.joinToString(", ").ifBlank { "Shipment ${code ?: id}" }
    val qty = items.sumOf { it.allocatedQuantity }
    val status = when (status?.trim()?.uppercase()) {
        "PENDING", "ASSIGNED", "DRIVER_ASSIGNED" -> JobStatus.AVAILABLE
        "DRIVER_ACCEPTED", "ACCEPTED", "IN_TRANSIT", "PICKING_UP", "ARRIVED" -> JobStatus.ACCEPTED
        "DELIVERED", "COMPLETED" -> JobStatus.COMPLETED
        "CANCELLED", "REJECTED" -> JobStatus.CANCELLED
        else -> JobStatus.UNKNOWN
    }
    return Job(
        id = id.toString(),
        pickupLocation = pickupStop?.address ?: "",
        pickupPlace = pickupStop?.address ?: "",
        pickupTime = "",
        pickupLat = pickupStop?.latitude ?: 0.0,
        pickupLon = pickupStop?.longitude ?: 0.0,
        dropoffLocation = deliveryStop?.address ?: "",
        dropoffPlace = deliveryStop?.address ?: "",
        dropoffTime = "",
        dropoffLat = deliveryStop?.latitude ?: 0.0,
        dropoffLon = deliveryStop?.longitude ?: 0.0,
        cargo = cargo,
        quantity = if (qty > 0) "$qty units" else "",
        distanceKm = distanceKm,
        estimatedTime = if (estimatedMinutes > 0) "${estimatedMinutes / 60}h ${estimatedMinutes % 60}m" else "",
        payoutKsh = 0,
        customer = driverInstructions ?: code ?: "",
        deliveryOtp = "",
        status = status,
        isNew = status == JobStatus.AVAILABLE,
        shipmentId = id
    )
}

@Serializable
data class ShipmentStop(
    val id: Long = 0L,
    val stopType: String? = null,
    val partyId: Long = 0L,
    val address: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val stopSequence: Int = 0,
    val status: String? = null,
    val instructions: String? = null,
    val arrivedAt: String? = null,
    val completedAt: String? = null,
    val createdAt: String = ""
)

@Serializable
data class ShipmentItem(
    val id: Long = 0L,
    val orderItemId: Long = 0L,
    val productId: Long = 0L,
    val productName: String? = null,
    val allocatedQuantity: Int = 0,
    val unitPrice: Double = 0.0
)

@Serializable
data class Shipment(
    val id: Long = 0L,
    val code: String? = null,
    val orderId: Long = 0L,
    val status: String? = null,
    val driverId: Long = 0L,
    val driverName: String? = null,
    val driverPhone: String? = null,
    val vehicleType: String? = null,
    val vehicleNumber: String? = null,
    val estimatedWeightKg: Int = 0,
    val estimatedVolumeM3: Double = 0.0,
    val driverInstructions: String? = null,
    val distanceKm: Double = 0.0,
    val estimatedMinutes: Int = 0,
    val assignedAt: String? = null,
    val acceptedAt: String? = null,
    val startedAt: String? = null,
    val completedAt: String? = null,
    val cancellationReason: String? = null,
    val createdAt: String = "",
    val stops: List<ShipmentStop> = emptyList(),
    val items: List<ShipmentItem> = emptyList()
)

@Serializable
data class SettlementAllocation(
    val id: Long = 0L,
    val uuid: String? = null,
    val settlementId: Long = 0L,
    val allocationType: String? = null,
    val amount: Double = 0.0,
    val description: String? = null,
    val recipientUserId: Long = 0L,
    val walletTransactionId: Long = 0L,
    val ledgerJournalEntryId: Long = 0L,
    val createdAt: String = ""
)

@Serializable
data class Settlement(
    val id: Long = 0L,
    val uuid: String? = null,
    val settlementReference: String? = null,
    val shipmentId: Long = 0L,
    val orderId: Long = 0L,
    val sellerId: Long = 0L,
    val buyerId: Long = 0L,
    val transportProviderId: Long = 0L,
    val paymentId: Long = 0L,
    val status: String? = null,
    val grossAmount: Double = 0.0,
    val commissionAmount: Double = 0.0,
    val transportFeeAmount: Double = 0.0,
    val platformRevenue: Double = 0.0,
    val sellerNetEarnings: Double = 0.0,
    val transportProviderPayable: Double = 0.0,
    val buyerPaidAmount: Double = 0.0,
    val description: String? = null,
    val createdAt: String = "",
    val settlementDate: String? = null,
    val settledAt: String? = null,
    val confirmedAt: String? = null,
    val failedAt: String? = null,
    val failureReason: String? = null,
    val retryCount: Int = 0,
    val allocations: List<SettlementAllocation> = emptyList()
)