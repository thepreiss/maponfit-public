package com.maponfit.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.maponfit.data.api.RetrofitClient
import com.maponfit.data.model.OrsRequest
import com.maponfit.data.model.PlaceResponse
import com.maponfit.data.model.Route
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class SearchState {
    object Idle : SearchState()
    object Loading : SearchState()
    data class PlacesFound(val places: List<PlaceResponse>) : SearchState()
    data class RoutesFound(val routes: List<Route>) : SearchState()
    data class Error(val message: String) : SearchState()
}

class SearchViewModel : ViewModel() {

    private val _searchState = MutableStateFlow<SearchState>(SearchState.Idle)
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()

    // O Nominatim as vezes precisa de debounce, mas por agora chamamos ao clicar "Buscar"
    fun searchPlace(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _searchState.value = SearchState.Loading
            try {
                val results = RetrofitClient.nominatimApi.searchPlaces(query)
                _searchState.value = SearchState.PlacesFound(results)
            } catch (e: Exception) {
                _searchState.value = SearchState.Error("Erro ao buscar local: ${e.message}")
            }
        }
    }

    // Busca as 3 rotas do ORS
    fun calculateRoutes(origin: LatLng, destination: LatLng, apiKey: String) {
        viewModelScope.launch {
            _searchState.value = SearchState.Loading
            try {
                // ORS espera as coordenadas no formato [longitude, latitude]
                val request = OrsRequest(
                    coordinates = listOf(
                        listOf(origin.longitude, origin.latitude),
                        listOf(destination.longitude, destination.latitude)
                    )
                )

                // Chamamos o profile 'foot-walking'
                val response = RetrofitClient.orsApi.getDirections("foot-walking", apiKey, request)
                _searchState.value = SearchState.RoutesFound(response.routes)
            } catch (e: Exception) {
                _searchState.value = SearchState.Error("Erro ao calcular rota: ${e.message}")
            }
        }
    }
}
