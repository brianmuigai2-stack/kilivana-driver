package com.example.kilivana_driver.data.network

import com.example.kilivana_driver.data.model.Settlement
import com.example.kilivana_driver.data.model.Shipment
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ShipmentRepository(
    private val api: ShipmentApi = ApiClient.create(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun getMyShipments(): Result<List<Shipment>> = withContext(ioDispatcher) {
        runCatching { api.getMyShipments() }.map { it.data.orEmpty() }
    }

    suspend fun getShipment(id: Long): Result<Shipment> = withContext(ioDispatcher) {
        runCatching { api.getShipment(id) }.map { it.data!! }
    }

    suspend fun requestOtp(shipmentId: Long): Result<Shipment> = withContext(ioDispatcher) {
        runCatching { api.requestOtp(shipmentId) }.map { it.data!! }
    }

    suspend fun confirmDelivery(shipmentId: Long, otp: String): Result<Shipment> = withContext(ioDispatcher) {
        runCatching { api.confirmDelivery(shipmentId, otp) }.map { it.data!! }
    }

    suspend fun getSettlement(shipmentId: Long): Result<Settlement> = withContext(ioDispatcher) {
        runCatching { api.getSettlement(shipmentId) }.map { it.data!! }
    }
}