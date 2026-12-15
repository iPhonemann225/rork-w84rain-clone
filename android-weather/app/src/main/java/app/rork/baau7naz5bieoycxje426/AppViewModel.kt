package app.rork.baau7naz5bieoycxje426

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.rork.baau7naz5bieoycxje426.data.Forecast
import app.rork.baau7naz5bieoycxje426.data.Place
import app.rork.baau7naz5bieoycxje426.data.WeatherService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("w84rain", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    var places by mutableStateOf(listOf(Place.newYork))
        private set
    var selectedId by mutableStateOf(Place.newYork.id)
        private set
    var forecasts by mutableStateOf(mapOf<String, Forecast>())
        private set
    var failed by mutableStateOf(setOf<String>())
        private set
    var imperial by mutableStateOf(prefs.getBoolean("imperial", true))
        private set
    var fahrenheit by mutableStateOf(prefs.getBoolean("fahrenheit", true))
        private set

    val selected: Place? get() = places.firstOrNull { it.id == selectedId } ?: places.firstOrNull()
    val forecast: Forecast? get() = selected?.let { forecasts[it.id] }

    init {
        prefs.getString("places", null)?.let { s ->
            runCatching { json.decodeFromString<List<Place>>(s) }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?.let { places = it }
        }
        prefs.getString("selected", null)?.let { id ->
            if (places.any { it.id == id }) selectedId = id else selectedId = places.first().id
        }
        if (places.none { it.id == selectedId }) selectedId = places.first().id
        refreshAll()
    }

    private fun save() {
        prefs.edit()
            .putString("places", json.encodeToString(places))
            .putString("selected", selectedId)
            .apply()
    }

    fun select(id: String) {
        selectedId = id
        save()
    }

    fun updateImperial(v: Boolean) {
        imperial = v
        prefs.edit().putBoolean("imperial", v).apply()
        refreshAll()
    }

    fun updateFahrenheit(v: Boolean) {
        fahrenheit = v
        prefs.edit().putBoolean("fahrenheit", v).apply()
        refreshAll()
    }

    fun add(place: Place) {
        if (places.none { it.id == place.id }) {
            places = places + place
        }
        selectedId = place.id
        save()
        refresh(place)
    }

    fun remove(id: String) {
        if (places.size <= 1) return
        places = places.filter { it.id != id }
        if (selectedId == id) selectedId = places.first().id
        save()
    }

    fun refreshAll() {
        viewModelScope.launch {
            places.map { p -> async { load(p) } }.awaitAll()
        }
    }

    fun refresh(place: Place) {
        viewModelScope.launch { load(place) }
    }

    fun retry() {
        selected?.let { p ->
            failed = failed - p.id
            refresh(p)
        }
    }

    private suspend fun load(place: Place) {
        try {
            val f = WeatherService.fetch(place, imperial, fahrenheit)
            forecasts = forecasts + (place.id to f)
            failed = failed - place.id
        } catch (e: Exception) {
            if (!forecasts.containsKey(place.id)) failed = failed + place.id
        }
    }

    // ---------- Location ----------

    private fun hasPermission() = ContextCompat.checkSelfPermission(
        getApplication(), Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun requestLocation() {
        if (!hasPermission()) return
        val lm = getApplication<Application>().getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val last = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null) {
            onLocation(last)
            return
        }
        runCatching {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(
                    LocationManager.NETWORK_PROVIDER,
                    object : LocationListener {
                        override fun onLocationChanged(location: Location) = onLocation(location)
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    },
                    android.os.Looper.getMainLooper(),
                )
            }
        }
    }

    private fun onLocation(loc: Location) {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    val a = Geocoder(getApplication(), Locale.US).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
                    a?.locality ?: a?.subAdminArea ?: a?.adminArea
                }.getOrNull()
            } ?: "My Location"
            val here = Place("current-location", name, loc.latitude, loc.longitude, true)
            val wasSelected = selectedId == here.id
            val hadHere = places.any { it.id == here.id }
            places = listOf(here) + places.filter { it.id != here.id }
            if (!hadHere && prefs.getString("selected", null) == null) selectedId = here.id
            if (wasSelected) selectedId = here.id
            save()
            load(here)
        }
    }
}
