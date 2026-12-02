package com.example.data.network

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class PayPalOrderRequest(
    val conversationId: String,
    val creatorId: String,
    val requesterId: String,
    val amountCents: Long,
    val currency: String,
    val durationTier: String,
    val intent: String = "AUTHORIZE"
)

@JsonClass(generateAdapter = true)
data class PayPalOrderResponse(
    val orderId: String,
    val approvalUrl: String,
    val status: String
)

@JsonClass(generateAdapter = true)
data class PayPalCaptureRequest(
    val conversationId: String,
    val orderId: String
)

@JsonClass(generateAdapter = true)
data class PayPalCaptureResponse(
    val captureId: String,
    val status: String
)

@JsonClass(generateAdapter = true)
data class PayPalOnboardingRequest(
    val userId: String,
    val paypalEmail: String,
    val country: String
)

@JsonClass(generateAdapter = true)
data class PayPalOnboardingResponse(
    val merchantId: String,
    val onboardingUrl: String
)

@JsonClass(generateAdapter = true)
data class PayPalPayoutRequest(
    val userId: String,
    val recipientPaypalEmail: String,
    val amountCents: Long,
    val currency: String,
    val destinationMethod: String
)

@JsonClass(generateAdapter = true)
data class PayPalPayoutResponse(
    val payoutBatchId: String,
    val status: String
)

@JsonClass(generateAdapter = true)
data class PayPalRefundRequest(
    val conversationId: String,
    val orderId: String
)

@JsonClass(generateAdapter = true)
data class PayPalRefundResponse(
    val refundId: String,
    val status: String
)

interface PayPalBackendApi {
    @POST("api/paypal/orders")
    suspend fun createOrder(
        @Header("Authorization") bearerToken: String,
        @Body body: PayPalOrderRequest
    ): PayPalOrderResponse

    @POST("api/paypal/orders/capture")
    suspend fun captureOrder(
        @Header("Authorization") bearerToken: String,
        @Body body: PayPalCaptureRequest
    ): PayPalCaptureResponse

    @POST("api/paypal/connect/onboarding-link")
    suspend fun createOnboardingLink(
        @Header("Authorization") bearerToken: String,
        @Body body: PayPalOnboardingRequest
    ): PayPalOnboardingResponse

    @POST("api/paypal/payouts")
    suspend fun requestPayout(
        @Header("Authorization") bearerToken: String,
        @Body body: PayPalPayoutRequest
    ): PayPalPayoutResponse

    @POST("api/paypal/refund")
    suspend fun triggerRefund(
        @Header("Authorization") bearerToken: String,
        @Body body: PayPalRefundRequest
    ): PayPalRefundResponse
}

class PayPalBackendClient {
    val backendBaseUrl: String = BuildConfig.PAYPAL_BACKEND_URL.trim()
    val clientId: String = BuildConfig.PAYPAL_CLIENT_ID.trim()

    val isConfigured: Boolean
        get() = backendBaseUrl.startsWith("https://") || backendBaseUrl.startsWith("http://")

    private val api: PayPalBackendApi? by lazy {
        if (!isConfigured) return@lazy null
        val normalizedUrl = if (backendBaseUrl.endsWith("/")) backendBaseUrl else "$backendBaseUrl/"
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PayPalBackendApi::class.java)
    }

    suspend fun createOrder(
        firebaseIdToken: String,
        request: PayPalOrderRequest
    ): Result<PayPalOrderResponse> {
        val service = api ?: return Result.failure(
            IllegalStateException("PayPal backend URL is not configured in Secrets (PAYPAL_BACKEND_URL).")
        )
        return try {
            Result.success(service.createOrder("Bearer $firebaseIdToken", request))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun captureOrder(
        firebaseIdToken: String,
        request: PayPalCaptureRequest
    ): Result<PayPalCaptureResponse> {
        val service = api ?: return Result.failure(
            IllegalStateException("PayPal backend URL is not configured in Secrets (PAYPAL_BACKEND_URL).")
        )
        return try {
            Result.success(service.captureOrder("Bearer $firebaseIdToken", request))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createOnboardingLink(
        firebaseIdToken: String,
        request: PayPalOnboardingRequest
    ): Result<PayPalOnboardingResponse> {
        val service = api ?: return Result.failure(
            IllegalStateException("PayPal partner onboarding backend URL is not configured in Secrets (PAYPAL_BACKEND_URL).")
        )
        return try {
            Result.success(service.createOnboardingLink("Bearer $firebaseIdToken", request))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestPayout(
        firebaseIdToken: String,
        request: PayPalPayoutRequest
    ): Result<PayPalPayoutResponse> {
        val service = api ?: return Result.failure(
            IllegalStateException("PayPal payout backend URL is not configured in Secrets (PAYPAL_BACKEND_URL).")
        )
        return try {
            Result.success(service.requestPayout("Bearer $firebaseIdToken", request))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun triggerRefund(
        firebaseIdToken: String,
        request: PayPalRefundRequest
    ): Result<PayPalRefundResponse> {
        val service = api ?: return Result.failure(
            IllegalStateException("PayPal refund backend URL is not configured (PAYPAL_BACKEND_URL).")
        )
        return try {
            Result.success(service.triggerRefund("Bearer $firebaseIdToken", request))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
