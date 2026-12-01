package com.maponfit.data.model

import com.google.gson.annotations.SerializedName

data class OrsResponse(
    val routes: List<Route>
)

data class Route(
    val summary: Summary,
    val segments: List<Segment>,
    val geometry: String // Encoded polyline
)

data class Summary(
    val distance: Double,
    val duration: Double
)

data class Segment(
    val distance: Double,
    val duration: Double,
    val steps: List<Step>
)

data class Step(
    val distance: Double,
    val duration: Double,
    val type: Int,
    val instruction: String,
    val name: String,
    @SerializedName("way_points")
    val wayPoints: List<Int> // Indica os indices na geometria (polyline) correspondentes a este passo
)
