package com.example.kilivana_driver.data.network

import com.example.kilivana_driver.data.model.ApiResponse
import com.example.kilivana_driver.data.model.Settlement
import com.example.kilivana_driver.data.model.Shipment
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ShipmentApi {
    @GET("api/v1/driver/shipments")
    suspend fun getMyShipments(@Query("driverId") driverId: Long): ApiResponse<List<Shipment>>

    @GET("api/v1/driver/shipments/{shipmentId}")
    suspend fun getShipment(
        @Path("shipmentId") shipmentId: Long,
        @Query("driverId") driverId: Long
    ): ApiResponse<Shipment>

    @PUT("api/v1/driver/shipments/{shipmentId}/accept")
    suspend fun acceptShipment(
        @Path("shipmentId") shipmentId: Long,
        @Query("driverId") driverId: Long
    ): ApiResponse<Shipment>

    @PUT("api/v1/driver/shipments/{shipmentId}/stops/{stopId}/arrive")
    suspend fun arriveAtStop(
        @Path("shipmentId") shipmentId: Long,
        @Path("stopId") stopId: Long,
        @Query("driverId") driverId: Long,
        @Body body: Map<String, Any>
    ): ApiResponse<Shipment>

    @PUT("api/v1/driver/shipments/{shipmentId}/stops/{stopId}/complete")
    suspend fun completeStop(
        @Path("shipmentId") shipmentId: Long,
        @Path("stopId") stopId: Long,
        @Query("driverId") driverId: Long,
        @Body body: Map<String, Any>
    ): ApiResponse<Shipment>

    @POST("api/v1/driver/shipments/{shipmentId}/request-otp")
    suspend fun requestOtp(
        @Path("shipmentId") shipmentId: Long,
        @Query("driverId") driverId: Long
    ): ApiResponse<Shipment>

    @POST("api/v1/driver/shipments/{shipmentId}/confirm-delivery")
    suspend fun confirmDelivery(
        @Path("shipmentId") shipmentId: Long,
        @Query("driverId") driverId: Long,
        @Body body: Map<String, Any>
    ): ApiResponse<Shipment>

    @GET("api/v1/driver/shipments/{shipmentId}/settlement")
    suspend fun getSettlement(
        @Path("shipmentId") shipmentId: Long,
        @Query("driverId") driverId: Long
    ): ApiResponse<Settlement>
}