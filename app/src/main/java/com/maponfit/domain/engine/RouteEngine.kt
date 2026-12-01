package com.maponfit.domain.engine

import android.location.Location
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.PolyUtil
import com.maponfit.data.model.Route
import com.maponfit.data.model.Step

class RouteEngine(private val route: Route) {

    private val polylinePoints: List<LatLng> = PolyUtil.decode(route.geometry)
    private val allSteps: List<Step> = route.segments.flatMap { it.steps }
    
    private var currentStepIndex = 0

    // Tolerance in meters for off-route detection
    private val OFF_ROUTE_TOLERANCE_METERS = 40.0
    // Distance in meters to notify about the next turn
    private val TURN_ALERT_DISTANCE_METERS = 30.0

    sealed class NavigationEvent {
        data class InstructionUpdate(val instruction: String, val distanceToTurn: Int, val emoji: String) : NavigationEvent()
        data class OffRoute(val message: String) : NavigationEvent()
        data class Arrived(val message: String) : NavigationEvent()
    }

    fun processLocation(location: Location): NavigationEvent {
        val userLatLng = LatLng(location.latitude, location.longitude)

        // 1. Verificar se o usuário saiu da rota (Off-Route)
        val isOnPath = PolyUtil.isLocationOnPath(userLatLng, polylinePoints, true, OFF_ROUTE_TOLERANCE_METERS)
        if (!isOnPath) {
            return NavigationEvent.OffRoute("Você saiu da rota. Recalculando...")
        }

        // 2. Lógica para o passo atual
        if (currentStepIndex >= allSteps.size) {
            return NavigationEvent.Arrived("Você chegou ao seu destino! \uD83C\uDFC1")
        }

        val currentStep = allSteps[currentStepIndex]
        
        // Ponto final deste passo (onde ocorre a curva)
        val endWayPointIndex = currentStep.wayPoints.lastOrNull() ?: return NavigationEvent.OffRoute("Erro na rota")
        val stepEndLatLng = polylinePoints[endWayPointIndex]

        // Calcular distância do usuário até a próxima curva
        val distanceToTurn = calculateDistance(userLatLng, stepEndLatLng)

        // 3. Atualização de Estado (Avançar Passo)
        // Se o usuário chegou muito perto do ponto de curva (ex: menos de 10 metros)
        // Ou já passou por ele, avançamos para a próxima instrução.
        if (distanceToTurn < 15.0) {
            currentStepIndex++
            if (currentStepIndex >= allSteps.size) {
                return NavigationEvent.Arrived("Você chegou ao seu destino! \uD83C\uDFC1")
            }
        }

        // Pega a instrução real que o usuário deve seguir agora
        val activeStep = allSteps[currentStepIndex]
        val activeDistance = calculateDistance(userLatLng, polylinePoints[activeStep.wayPoints.last()])
        
        val emoji = getEmojiForManeuver(activeStep.type)
        return NavigationEvent.InstructionUpdate(
            instruction = activeStep.instruction,
            distanceToTurn = activeDistance.toInt(),
            emoji = emoji
        )
    }

    private fun calculateDistance(start: LatLng, end: LatLng): Float {
        val results = FloatArray(1)
        Location.distanceBetween(start.latitude, start.longitude, end.latitude, end.longitude, results)
        return results[0]
    }

    // Mapeamento dos códigos do ORS para Emojis Visuais para a Pulseira
    private fun getEmojiForManeuver(type: Int): String {
        return when (type) {
            0, 1 -> "⬆️" // Seguir em frente
            2, 4 -> "↗️" // Virar levemente a direita
            3 -> "➡️" // Virar a direita
            5 -> "↪️" // Curva acentuada a direita
            6, 8 -> "↖️" // Virar levemente a esquerda
            7 -> "⬅️" // Virar a esquerda
            9 -> "↩️" // Curva acentuada a esquerda
            10 -> "🏁" // Chegada
            else -> "⬆️"
        }
    }
}
