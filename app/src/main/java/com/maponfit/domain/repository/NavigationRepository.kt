package com.maponfit.domain.repository

import com.google.android.gms.maps.model.LatLng
import com.maponfit.data.model.Route

object NavigationRepository {
    var activeRoute: Route? = null
    var destination: LatLng? = null
}
