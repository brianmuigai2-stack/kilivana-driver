package com.example.kilivana_driver.data.network

import com.example.kilivana_driver.data.model.ApiResponse
import com.example.kilivana_driver.data.model.SellerPayout
import com.example.kilivana_driver.data.model.SellerPayoutAccount
import com.example.kilivana_driver.data.model.SellerWallet
import com.example.kilivana_driver.data.model.WalletSummary
import com.example.kilivana_driver.data.model.WalletTransaction
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface WalletApi {
    @GET("api/v1/wallet/me")
    suspend fun getMyWallet(): ApiResponse<SellerWallet>

    @GET("api/v1/wallet/me/summary")
    suspend fun getSummary(): ApiResponse<WalletSummary>

    @GET("api/v1/wallet/me/transactions")
    suspend fun getTransactions(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): ApiResponse<List<WalletTransaction>>

    @GET("api/v1/wallet/me/earnings")
    suspend fun getEarnings(@Query("period") period: String? = null): ApiResponse<Map<String, Any>>

    @GET("api/v1/wallet/me/withdrawals")
    suspend fun getWithdrawals(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): ApiResponse<List<SellerPayout>>

    @GET("api/v1/wallet/me/withdrawals/{payoutId}")
    suspend fun getWithdrawal(@Path("payoutId") payoutId: Long): ApiResponse<SellerPayout>

    @GET("api/v1/wallet/me/withdrawals/eligible")
    suspend fun getWithdrawalEligibility(): ApiResponse<Map<String, Any>>

    @POST("api/v1/wallet/me/withdrawals")
    suspend fun requestWithdrawal(@Body body: Map<String, Any>): ApiResponse<SellerPayout>

    @GET("api/v1/wallet/me/payout-accounts")
    suspend fun getPayoutAccounts(): ApiResponse<List<SellerPayoutAccount>>

    @GET("api/v1/wallet/me/payout-accounts/default")
    suspend fun getDefaultPayoutAccount(): ApiResponse<SellerPayoutAccount>

    @GET("api/v1/wallet/me/payout-accounts/{accountId}")
    suspend fun getPayoutAccount(@Path("accountId") accountId: Long): ApiResponse<SellerPayoutAccount>

    @POST("api/v1/wallet/me/payout-accounts")
    suspend fun createPayoutAccount(@Body body: Map<String, Any>): ApiResponse<SellerPayoutAccount>

    @PUT("api/v1/wallet/me/payout-accounts/{accountId}")
    suspend fun updatePayoutAccount(
        @Path("accountId") accountId: Long,
        @Body body: Map<String, Any>
    ): ApiResponse<SellerPayoutAccount>
}