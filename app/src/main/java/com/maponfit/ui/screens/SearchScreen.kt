package com.maponfit.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.PolyUtil
import com.google.maps.android.compose.*
import com.maponfit.BuildConfig
import com.maponfit.service.NavigationService
import com.maponfit.viewmodel.SearchState
import com.maponfit.viewmodel.SearchViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(viewModel: SearchViewModel = viewModel()) {
    val context = LocalContext.current
    val searchState by viewModel.searchState.collectAsState()

    // Onde o usuario esta (Simulando SP para testes iniciais)
    val currentLocation = LatLng(-23.5505, -46.6333)

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(currentLocation, 14f)
    }

    var searchQuery by remember { mutableStateOf("") }
    
    // Lista de polilinhas (rotas) desenhadas no mapa
    var polylines by remember { mutableStateOf<List<List<LatLng>>>(emptyList()) }
    var selectedRouteIndex by remember { mutableStateOf<Int?>(null) }
    var isNavigating by remember { mutableStateOf(false) }

    // Launcher para solicitar permissoes necessarias na Fase 3
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted && selectedRouteIndex != null && searchState is SearchState.RoutesFound) {
            com.maponfit.domain.repository.NavigationRepository.activeRoute = (searchState as SearchState.RoutesFound).routes[selectedRouteIndex!!]
            com.maponfit.domain.repository.NavigationRepository.destination = polylines[selectedRouteIndex!!].last()
        }
        if (allGranted) {
            // Inicia o Foreground Service
            val intent = Intent(context, NavigationService::class.java).apply {
                action = NavigationService.ACTION_START_NAVIGATION
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            isNavigating = true
            Toast.makeText(context, "Navegacao iniciada e rodando em background!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Permissoes necessarias foram negadas.", Toast.LENGTH_LONG).show()
        }
    }

    // Efeito para mover a camera e desenhar polilinhas quando as rotas chegarem
    LaunchedEffect(searchState) {
        when (val state = searchState) {
            is SearchState.RoutesFound -> {
                polylines = state.routes.map { route ->
                    PolyUtil.decode(route.geometry)
                }
                selectedRouteIndex = 0 // Seleciona a primeira por padrao
                
                if (polylines.isNotEmpty() && polylines[0].isNotEmpty()) {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(polylines[0][0], 14f)
                    )
                }
            }
            is SearchState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MapOnFit") }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState
            ) {
                Marker(
                    state = MarkerState(position = currentLocation),
                    title = "Sua Localizacao"
                )

                // Desenhar as Rotas
                polylines.forEachIndexed { index, path ->
                    val isSelected = index == selectedRouteIndex
                    Polyline(
                        points = path,
                        color = if (isSelected) Color.Blue else Color.Gray,
                        width = if (isSelected) 15f else 10f,
                        zIndex = if (isSelected) 1f else 0f,
                        clickable = true,
                        onClick = {
                            selectedRouteIndex = index
                        }
                    )
                }
            }

            if (!isNavigating) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .align(Alignment.TopCenter)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Buscar destino (ex: Av Paulista, 1000)") },
                        trailingIcon = {
                            IconButton(onClick = { viewModel.searchPlace(searchQuery) }) {
                                Icon(imageVector = Icons.Default.Search, contentDescription = "Buscar")
                            }
                        },
                        singleLine = true,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )

                    // Resultados da Busca (Nominatim)
                    if (searchState is SearchState.PlacesFound) {
                        val places = (searchState as SearchState.PlacesFound).places
                        Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                                items(places) { place ->
                                    ListItem(
                                        headlineContent = { Text(place.displayName) },
                                        modifier = Modifier.clickable {
                                            val destLatLng = LatLng(place.lat.toDouble(), place.lon.toDouble())
                                            val orsApiKey = BuildConfig.ORS_API_KEY
                                            viewModel.calculateRoutes(currentLocation, destLatLng, orsApiKey)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            
            // UI para iniciar ou parar Navegacao
            if (polylines.isNotEmpty() && selectedRouteIndex != null) {
                Button(
                    onClick = {
                        if (isNavigating) {
                            val intent = Intent(context, NavigationService::class.java).apply {
                                action = NavigationService.ACTION_STOP_NAVIGATION
                            }
                            context.startService(intent)
                            isNavigating = false
                            Toast.makeText(context, "Navegacao encerrada.", Toast.LENGTH_SHORT).show()
                        } else {
                            // Solicita permissoes antes de iniciar o servico
                            val permissionsToRequest = mutableListOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            permissionLauncher.launch(permissionsToRequest.toTypedArray())
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(32.dp)
                        .fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isNavigating) Color.Red else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(if (isNavigating) "Encerrar Navegacao" else "Iniciar Navegacao (Rota ${selectedRouteIndex!! + 1})")
                }
            }
        }
    }
}
