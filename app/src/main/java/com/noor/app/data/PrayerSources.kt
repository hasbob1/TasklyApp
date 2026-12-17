package com.noor.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

interface PrayerTimesSource {
    suspend fun fetch(lat: Double, lng: Double, date: LocalDate): PrayerTimes
}

class AladhanSource(private val http: HttpClient, private val method: Int = 5) : PrayerTimesSource {

    override suspend fun fetch(lat: Double, lng: Double, date: LocalDate): PrayerTimes {
        val day = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        val url = "https://api.aladhan.com/v1/timings/$day?latitude=$lat&longitude=$lng&method=$method"
        return parse(http.get(url))
    }

    companion object {
        fun parse(body: String): PrayerTimes {
            val timings = JSONObject(body).getJSONObject("data").getJSONObject("timings")
            val times = Prayer.entries.associateWith {
                LocalTime.parse(timings.getString(it.apiKey).substring(0, 5))
            }
            return PrayerTimes(times)
        }
    }
}

interface LocationSource {
    fun current(): Pair<Double, Double>?
}

class AndroidLocationSource(private val context: Context) : LocationSource {

    @SuppressLint("MissingPermission")
    override fun current(): Pair<Double, Double>? {
        val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        if (!granted) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return manager.getProviders(true)
            .mapNotNull { manager.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
            ?.let { it.latitude to it.longitude }
    }
}

interface PrayerProvider {
    suspend fun today(): PrayerTimes
}

class PrayerRepository(
    private val source: PrayerTimesSource,
    private val location: LocationSource,
    private val clock: () -> LocalDate = { LocalDate.now() }
) : PrayerProvider {

    private var cache: Triple<LocalDate, Pair<Double, Double>, PrayerTimes>? = null

    val isDefaultLocation: Boolean get() = location.current() == null

    override suspend fun today(): PrayerTimes {
        val date = clock()
        val here = coordinates()
        cache?.let { if (it.first == date && it.second == here) return it.third }
        return refresh()
    }

    suspend fun refresh(): PrayerTimes {
        val date = clock()
        val here = coordinates()
        val times = source.fetch(here.first, here.second, date)
        cache = Triple(date, here, times)
        return times
    }

    private fun coordinates() = location.current() ?: CAIRO

    companion object {
        val CAIRO = 30.0444 to 31.2357
    }
}
