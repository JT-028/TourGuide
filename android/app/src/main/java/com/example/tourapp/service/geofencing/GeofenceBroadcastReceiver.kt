package com.example.tourapp.service.geofencing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

/**
 * BroadcastReceiver for handling geofence transition events from Google Play Services
 */
class GeofenceBroadcastReceiver : BroadcastReceiver() {
    
    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent)
        
        if (geofencingEvent?.hasError() == true) {
            val errorMessage = "Geofencing error: ${geofencingEvent.errorCode}"
            android.util.Log.e("GeofenceBroadcastReceiver", errorMessage)
            return
        }
        
        // Get the transition type
        val geofenceTransition = geofencingEvent?.geofenceTransition
        
        // Test that a valid transition was reported
        if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER ||
            geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT) {
            
            android.util.Log.d("GeofenceBroadcastReceiver", "Geofence transition: $geofenceTransition")
            
            // Start the GeofencingService to handle the event
            val serviceIntent = Intent(context, GeofencingService::class.java).apply {
                putExtra(GeofencingService.EXTRA_ACTION, "handle_geofence_transition")
                // Store the transition type and triggering geofences as separate extras
                putExtra("geofence_transition", geofenceTransition)
                putExtra("triggering_geofences", geofencingEvent?.triggeringGeofences?.map { it.requestId }?.toTypedArray())
            }
            context.startService(serviceIntent)
            
        } else {
            // Log the error
            android.util.Log.e("GeofenceBroadcastReceiver", "Invalid transition type: $geofenceTransition")
        }
    }
}
