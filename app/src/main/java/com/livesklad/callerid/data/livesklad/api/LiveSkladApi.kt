package com.livesklad.callerid.data.livesklad.api

import com.livesklad.callerid.data.livesklad.dto.AuthResponse
import com.livesklad.callerid.data.livesklad.dto.CounteragentListResponse
import com.livesklad.callerid.data.livesklad.dto.OrdersResponse
import com.livesklad.callerid.data.livesklad.dto.ShopsResponse
import com.livesklad.callerid.data.livesklad.dto.StatusesResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface LiveSkladApi {

    @FormUrlEncoded
    @POST("auth")
    suspend fun auth(
        @Field("login") login: String,
        @Field("password") password: String
    ): Response<AuthResponse>

    @GET("shops")
    suspend fun getShops(
        @Header("Authorization") token: String
    ): Response<ShopsResponse>

    @GET("counteragents")
    suspend fun searchCounteragents(
        @Header("Authorization") token: String,
        @Query("phone") phone: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): Response<CounteragentListResponse>

    @GET("company/orders")
    suspend fun getCompanyOrders(
        @Header("Authorization") token: String,
        @Query("counteragentId") counteragentId: String,
        @Query("isVisible") isVisible: Boolean = true,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("statusIds[]") statusIds: List<String> = emptyList(),
        @Query("sort") sort: String? = null
    ): Response<OrdersResponse>

    @GET("orders/{id}")
    suspend fun getOrderDetails(
        @Header("Authorization") token: String,
        @Path("id") orderId: String
    ): Response<JsonObject>

    @GET("statuses")
    suspend fun getStatuses(
        @Header("Authorization") token: String
    ): Response<StatusesResponse>
}

object LiveSkladApiFactory {

    const val BASE_URL = "https://api.livesklad.com/"

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun create(
        baseUrl: String = BASE_URL,
        client: OkHttpClient = defaultClient()
    ): LiveSkladApi {
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        return retrofit.create(LiveSkladApi::class.java)
    }

    fun defaultClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Accept", "application/json")
                        .header("User-Agent", "LiveSkladCallerId/0.1")
                        .build()
                )
            }
            .build()
}
