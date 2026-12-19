package dev.mynk.waymark

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices

internal const val supportsGoogle = true

@SuppressLint("MissingPermission")
internal fun googleSignal(context: Context): FusedSignal? {
    val app = context.applicationContext
    if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app) != ConnectionResult.SUCCESS)
        return null
    val client = LocationServices.getFusedLocationProviderClient(app)
    return object : FusedSignal {
        override fun mode(enabled: Boolean, complete: (Boolean) -> Unit) {
            client.setMockMode(enabled).addOnCompleteListener { complete(it.isSuccessful) }
        }

        override fun send(location: Location, complete: (Boolean) -> Unit) {
            client.setMockLocation(location).addOnCompleteListener { complete(it.isSuccessful) }
        }
    }
}
