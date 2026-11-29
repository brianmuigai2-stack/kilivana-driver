package com.example.kilivana_driver.data.network

import com.example.kilivana_driver.data.model.ApiResponse
import com.example.kilivana_driver.data.model.Settlement
import com.example.kilivana_driver.data.model.Shipment
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ShipmentApi {
    @GET("api/v1/driver/shipments")
    suspend fun getMyShipments(): ApiResponse<List<Shipment>>

    @GET("api/v1/driver/shipments/{shipmentId}")
    suspend fun getShipment(@Path("shipmentId") shipmentId: Long): ApiResponse<Shipment>

    @POST("api/v1/driver/shipments/{shipmentId}/request-otp")
    suspend fun requestOtp(@Path("shipmentId") shipmentId: Long): ApiResponse<Shipment>

    @POST("api/v1/driver/shipments/{shipmentId}/confirm-delivery")
    suspend fun confirmDelivery(
        @Path("shipmentId") shipmentId: Long,
        @Query("otp") otp: String
    ): ApiResponse<Shipment>

    @GET("api/v1/driver/shipments/{shipmentId}/settlement")
    suspend fun getSettlement(@Path("shipmentId") shipmentId: Long): ApiResponse<Settlement>
}