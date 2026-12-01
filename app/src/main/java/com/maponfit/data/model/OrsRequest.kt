package com.maponfit.data.model

import com.google.gson.annotations.SerializedName

data class OrsRequest(
    val coordinates: List<List<Double>>, // [ [lon1, lat1], [lon2, lat2] ]
    @SerializedName("alternative_routes")
    val alternativeRoutes: AlternativeRoutes? = null
)

data class AlternativeRoutes(
    @SerializedName("target_count")
    val targetCount: Int = 3
)
