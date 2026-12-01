package com.maponfit.data.api

import com.maponfit.data.model.OrsRequest
import com.maponfit.data.model.OrsResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface OpenRouteServiceApi {
    @POST("v2/directions/{profile}")
    suspend fun getDirections(
        @Path("profile") profile: String,
        @Header("Authorization") apiKey: String,
        @Body request: OrsRequest
    ): OrsResponse
}
