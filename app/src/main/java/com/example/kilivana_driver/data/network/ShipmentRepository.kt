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
    suspend fun getMyShipments(driverId: Long): Result<List<Shipment>> = withContext(ioDispatcher) {
        runCatching { api.getMyShipments(driverId) }.map { it.data.orEmpty() }
    }

    suspend fun getShipment(id: Long, driverId: Long): Result<Shipment> = withContext(ioDispatcher) {
        runCatching { api.getShipment(id, driverId) }.map { it.data!! }
    }

    suspend fun acceptShipment(shipmentId: Long, driverId: Long): Result<Shipment> = withContext(ioDispatcher) {
        runCatching { api.acceptShipment(shipmentId, driverId) }.map { it.data!! }
    }

    suspend fun arriveAtStop(shipmentId: Long, stopId: Long, driverId: Long, body: Map<String, Any>): Result<Shipment> =
        withContext(ioDispatcher) {
            runCatching { api.arriveAtStop(shipmentId, stopId, driverId, body) }.map { it.data!! }
        }

    suspend fun completeStop(shipmentId: Long, stopId: Long, driverId: Long, body: Map<String, Any>): Result<Shipment> =
        withContext(ioDispatcher) {
            runCatching { api.completeStop(shipmentId, stopId, driverId, body) }.map { it.data!! }
        }

    suspend fun requestOtp(shipmentId: Long, driverId: Long): Result<Shipment> = withContext(ioDispatcher) {
        runCatching { api.requestOtp(shipmentId, driverId) }.map { it.data!! }
    }

    suspend fun confirmDelivery(shipmentId: Long, driverId: Long, otp: String): Result<Shipment> =
        withContext(ioDispatcher) {
            runCatching { api.confirmDelivery(shipmentId, driverId, mapOf("otp" to otp)) }.map { it.data!! }
        }

    suspend fun getSettlement(shipmentId: Long, driverId: Long): Result<Settlement> = withContext(ioDispatcher) {
        runCatching { api.getSettlement(shipmentId, driverId) }.map { it.data!! }
    }
}