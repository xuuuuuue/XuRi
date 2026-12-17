package com.infinite.xuri.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt

object DeviceLocationHelper {

    private const val TAG = "DeviceLocation"

    val LOCATION_PERMISSIONS: Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun shouldShowPermissionRationale(context: Context): Boolean {
        val activity = context.findActivity() ?: return false
        return ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) || ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    fun openAppLocationSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openSystemLocationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    sealed interface LocationLookupOutcome {
        data class ResolvedAddress(
            val address: String,
            val latitude: Double,
            val longitude: Double
        ) : LocationLookupOutcome

        data class CoordinatesOnly(
            val coordinatesText: String,
            val latitude: Double,
            val longitude: Double
        ) : LocationLookupOutcome

        data class CoordinatesFailed(
            val reason: String,
            val locationServiceDisabled: Boolean = false
        ) : LocationLookupOutcome
    }

    /**
     * 通过系统 LocationManager 获取经纬度：
     * - 拿到坐标后尝试系统 Geocoder 与在线逆地理编码：成功返回 ResolvedAddress；
     * - 逆编码均失败时返回 CoordinatesOnly（回退显示经纬度，供弹窗手动编辑地址）；
     * - 经纬度也获取失败时返回 CoordinatesFailed（供弹窗选择最近使用地址）。
     */
    suspend fun fetchLocationOutcome(context: Context): LocationLookupOutcome = withContext(Dispatchers.IO) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val permissionGranted = fineGranted || coarseGranted
        Log.d(TAG, "1. 权限检查结果: fine=$fineGranted, coarse=$coarseGranted, granted=$permissionGranted")

        if (!permissionGranted) {
            val outcome = LocationLookupOutcome.CoordinatesFailed("请先授予定位权限")
            Log.w(TAG, "6. 最终返回失败: reason=${outcome.reason}")
            return@withContext outcome
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (locationManager == null) {
            Log.w(TAG, "2. 是否开启定位服务: LocationManager 为空（设备不支持定位服务）")
            val outcome = LocationLookupOutcome.CoordinatesFailed("当前设备不支持定位服务，请选择最近使用的地址")
            Log.w(TAG, "6. 最终返回失败: reason=${outcome.reason}")
            return@withContext outcome
        }

        val isLocationEnabled = LocationManagerCompat.isLocationEnabled(locationManager)
        val enabledProviders = runCatching { locationManager.getProviders(true) }.getOrNull().orEmpty()
        Log.d(TAG, "2. 是否开启定位服务: isLocationEnabled=$isLocationEnabled, enabledProviders=$enabledProviders")

        if (!isLocationEnabled) {
            val outcome = LocationLookupOutcome.CoordinatesFailed(
                reason = "手机位置信息未开启，请选择最近使用的地址或开启定位后重试",
                locationServiceDisabled = true
            )
            Log.w(TAG, "6. 最终返回失败: reason=${outcome.reason}, locationServiceDisabled=true")
            return@withContext outcome
        }

        val location = resolveCurrentOrLastLocation(context, locationManager)
        if (location == null) {
            val outcome = LocationLookupOutcome.CoordinatesFailed("暂未获取到当前经纬度，请选择最近使用的地址")
            Log.w(TAG, "6. 最终返回失败: reason=${outcome.reason}")
            return@withContext outcome
        }

        val coordsText = String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
        val addressText = reverseGeocodeOrNull(context, location.latitude, location.longitude)
        if (!addressText.isNullOrBlank()) {
            Log.i(
                TAG,
                "6. 最终返回自动地址: address=$addressText, lat=${location.latitude}, lon=${location.longitude}"
            )
            LocationLookupOutcome.ResolvedAddress(
                address = addressText,
                latitude = location.latitude,
                longitude = location.longitude
            )
        } else {
            Log.w(
                TAG,
                "6. 逆地理编码均失败，最终回退经纬度: coords=$coordsText, lat=${location.latitude}, lon=${location.longitude}"
            )
            LocationLookupOutcome.CoordinatesOnly(
                coordinatesText = coordsText,
                latitude = location.latitude,
                longitude = location.longitude
            )
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun peekCachedCoordinates(context: Context): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) return@withContext null
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null
        if (!LocationManagerCompat.isLocationEnabled(locationManager)) return@withContext null
        val cached = bestLastKnownLocation(locationManager) ?: return@withContext null
        cached.latitude to cached.longitude
    }

    suspend fun fetchLiveWeatherLabel(latitude: Double, longitude: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code&timezone=auto",
                latitude,
                longitude
            )
            val request = Request.Builder().url(url).build()
            withTimeoutOrNull(2_800L) {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string()?.takeIf { it.isNotBlank() } ?: return@use null
                    val current = JSONObject(body).optJSONObject("current") ?: return@use null
                    val temp = current.optDouble("temperature_2m", Double.NaN)
                    val code = current.optInt("weather_code", -1)
                    val (icon, desc) = mapWmoWeatherCode(code)
                    if (temp.isNaN()) {
                        "$icon $desc"
                    } else {
                        "$icon $desc ${temp.roundToInt()}℃"
                    }
                }
            }
        }.getOrNull()
    }

    private fun mapWmoWeatherCode(code: Int): Pair<String, String> = when (code) {
        0 -> "☀️" to "晴朗"
        1 -> "🌤️" to "大部晴朗"
        2 -> "⛅" to "多云"
        3 -> "☁️" to "阴天"
        45, 48 -> "🌫️" to "有雾"
        51, 53, 55, 56, 57 -> "🌦️" to "毛毛雨"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️" to "小雨"
        71, 73, 75, 77, 85, 86 -> "❄️" to "降雪"
        95, 96, 99 -> "⛈️" to "雷雨"
        else -> "🌤️" to "微风"
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveCurrentOrLastLocation(
        context: Context,
        locationManager: LocationManager
    ): Location? {
        // 1. 优先检查 2 分钟内的最近缓存位置，兼顾速度与实时性
        val freshCutoffMs = 2 * 60 * 1000L
        val cached = bestLastKnownLocation(locationManager)
        val cacheAgeMs = cached?.let { System.currentTimeMillis() - it.time }
        Log.d(
            TAG,
            "3. resolveCurrentOrLastLocation 缓存检查: provider=${cached?.provider}, lat=${cached?.latitude}, lon=${cached?.longitude}, ageMs=$cacheAgeMs"
        )
        val recentCached = cached?.takeIf { cacheAgeMs != null && cacheAgeMs <= freshCutoffMs }
        if (recentCached != null) {
            Log.d(
                TAG,
                "3. resolveCurrentOrLastLocation 命中2分钟内缓存: provider=${recentCached.provider}, lat=${recentCached.latitude}, lon=${recentCached.longitude}"
            )
            return recentCached
        }

        // 2. 并行请求所有可用定位源，拿到首个有效坐标立即返回并取消其余等待
        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.filter { provider ->
            runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
        }
        Log.d(TAG, "3. resolveCurrentOrLastLocation 尝试实时定位 providers=$candidateProviders")

        if (candidateProviders.isNotEmpty()) {
            val concurrentLocation = withTimeoutOrNull(3_500L) {
                coroutineScope {
                    val channel = Channel<Location?>(capacity = candidateProviders.size)
                    candidateProviders.forEach { provider ->
                        launch {
                            val loc = requestSingleLocation(context, locationManager, provider)
                            Log.d(
                                TAG,
                                "3. provider=$provider 实时定位返回: lat=${loc?.latitude}, lon=${loc?.longitude}, accuracy=${loc?.accuracy}"
                            )
                            channel.trySend(loc)
                        }
                    }
                    var resolved: Location? = null
                    repeat(candidateProviders.size) {
                        val candidate = channel.receive()
                        if (candidate != null) {
                            resolved = candidate
                            Log.d(
                                TAG,
                                "3. resolveCurrentOrLastLocation 采用实时坐标: provider=${candidate.provider}, lat=${candidate.latitude}, lon=${candidate.longitude}"
                            )
                            coroutineContext.cancelChildren()
                            return@coroutineScope resolved
                        }
                    }
                    null
                }
            }
            if (concurrentLocation != null) {
                return concurrentLocation
            }
            Log.w(TAG, "3. resolveCurrentOrLastLocation 并行实时定位超时或全部返回 null")
        }

        // 3. 实时定位超时（如室内弱 GPS 场景），回退系统最近一次已知位置
        val fallback = bestLastKnownLocation(locationManager)
        Log.d(
            TAG,
            "3. resolveCurrentOrLastLocation 回退 lastKnownLocation: provider=${fallback?.provider}, lat=${fallback?.latitude}, lon=${fallback?.longitude}"
        )
        return fallback
    }

    @SuppressLint("MissingPermission")
    private fun bestLastKnownLocation(locationManager: LocationManager): Location? {
        val providers = runCatching { locationManager.getProviders(true) }.getOrNull().orEmpty()
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        return best
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(
        context: Context,
        locationManager: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val cancellationSignal = CancellationSignal()
        cont.invokeOnCancellation { cancellationSignal.cancel() }
        runCatching {
            LocationManagerCompat.getCurrentLocation(
                locationManager,
                provider,
                cancellationSignal,
                ContextCompat.getMainExecutor(context)
            ) { location ->
                if (cont.isActive) {
                    cont.resume(location)
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "3. provider=$provider getCurrentLocation 异常: ${err.message}")
            if (cont.isActive) {
                cont.resume(null)
            }
        }
    }

    private suspend fun reverseGeocodeOrNull(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        // 1. 优先尝试系统 Geocoder（短超时，无 GMS 时快速切换在线逆编码）
        reverseGeocodeWithAndroidGeocoder(context, latitude, longitude)?.let { return it }

        // 2. 并行请求 Nominatim（街道与地标）与 BigDataCloud（城市与区县）
        val onlineAddress = coroutineScope {
            val nominatimDeferred = async {
                withTimeoutOrNull(3_200L) {
                    reverseGeocodeWithNominatim(latitude, longitude)
                }
            }
            val bigDataDeferred = async {
                withTimeoutOrNull(3_200L) {
                    reverseGeocodeWithBigDataCloud(latitude, longitude)
                }
            }
            nominatimDeferred.await() ?: bigDataDeferred.await()
        }
        return onlineAddress?.takeIf { it.isNotBlank() }
    }

    private suspend fun reverseGeocodeWithAndroidGeocoder(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        val isPresent = Geocoder.isPresent()
        Log.d(TAG, "4. 系统 Geocoder.isPresent()=$isPresent, lat=$latitude, lon=$longitude")
        if (!isPresent) return null

        val geocoder = Geocoder(context, Locale.SIMPLIFIED_CHINESE)
        val address = withTimeoutOrNull(1_500L) {
            withContext(Dispatchers.IO) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<Address?> { cont ->
                        runCatching {
                            geocoder.getFromLocation(
                                latitude,
                                longitude,
                                1,
                                object : Geocoder.GeocodeListener {
                                    override fun onGeocode(addresses: MutableList<Address>) {
                                        val first = addresses.firstOrNull()
                                        Log.d(TAG, "4. 系统 Geocoder onGeocode 返回 ${addresses.size} 条: first=$first")
                                        if (cont.isActive) cont.resume(first)
                                    }

                                    override fun onError(errorMessage: String?) {
                                        Log.w(TAG, "4. 系统 Geocoder onError: $errorMessage")
                                        if (cont.isActive) cont.resume(null)
                                    }
                                }
                            )
                        }.onFailure { err ->
                            Log.w(TAG, "4. 系统 Geocoder 调用异常: ${err.message}")
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }
                        .onFailure { err -> Log.w(TAG, "4. 系统 Geocoder(legacy) 异常: ${err.message}") }
                        .onSuccess { addr -> Log.d(TAG, "4. 系统 Geocoder(legacy) 返回: $addr") }
                        .getOrNull()
                }
            }
        }
        val formatted = address?.let(::formatAddress)
        Log.d(TAG, "4. 系统 Geocoder 最终解析结果: $formatted")
        return formatted
    }

    private suspend fun reverseGeocodeWithNominatim(
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1&accept-language=zh-CN",
            latitude,
            longitude
        )
        Log.d(TAG, "5. 请求 Nominatim URL: $url")
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "XuRiJournal/1.0 (Android)")
                .build()
            httpClient.newCall(request).execute().use { response ->
                Log.d(TAG, "5. Nominatim HTTP 状态码: ${response.code}, isSuccessful=${response.isSuccessful}")
                if (!response.isSuccessful) return@use null
                val body = response.body?.string()?.takeIf { it.isNotBlank() } ?: return@use null
                val json = JSONObject(body)
                val addr = json.optJSONObject("address") ?: return@use null

                val city = addr.optString("city").ifBlank {
                    addr.optString("town").ifBlank { addr.optString("state") }
                }
                val district = addr.optString("city_district").ifBlank {
                    addr.optString("district").ifBlank {
                        addr.optString("suburb").ifBlank { addr.optString("county") }
                    }
                }.takeIf { it != city } ?: ""
                val poi = json.optString("name").takeIf {
                    it.isNotBlank() && !it.all { ch -> ch.isDigit() }
                } ?: addr.optString("amenity").ifBlank {
                    addr.optString("building").ifBlank {
                        addr.optString("road").ifBlank { addr.optString("neighbourhood") }
                    }
                }
                val road = addr.optString("road").takeIf { it.isNotBlank() && it != poi }

                val areaPart = listOf(city, district).filter { it.isNotBlank() }.distinct().joinToString("")
                val detailPart = listOfNotNull(poi.takeIf { it.isNotBlank() }, road).firstOrNull()

                when {
                    areaPart.isNotBlank() && !detailPart.isNullOrBlank() -> "$areaPart · $detailPart"
                    !detailPart.isNullOrBlank() -> detailPart
                    areaPart.isNotBlank() -> areaPart
                    else -> json.optString("display_name").substringBefore(",").takeIf { it.isNotBlank() }
                }?.take(32)
            }
        }.onSuccess { resolved ->
            Log.d(TAG, "5. Nominatim 解析结果: success=${!resolved.isNullOrBlank()}, address=$resolved")
        }.onFailure { err ->
            Log.w(TAG, "5. Nominatim 请求失败: ${err.message}")
        }.getOrNull()
    }

    private suspend fun reverseGeocodeWithBigDataCloud(
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.6f&longitude=%.6f&localityLanguage=zh",
            latitude,
            longitude
        )
        Log.d(TAG, "5. 请求 BigDataCloud URL: $url")
        runCatching {
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { response ->
                Log.d(TAG, "5. BigDataCloud HTTP 状态码: ${response.code}, isSuccessful=${response.isSuccessful}")
                if (!response.isSuccessful) return@use null
                val body = response.body?.string()?.takeIf { it.isNotBlank() } ?: return@use null
                val json = JSONObject(body)
                val province = json.optString("principalSubdivision").trim()
                val city = json.optString("city").trim()
                val locality = json.optString("locality").trim()

                val adminArr = json.optJSONObject("localityInfo")?.optJSONArray("administrative")
                var subPlace = ""
                if (adminArr != null && adminArr.length() > 0) {
                    val lastObj = adminArr.optJSONObject(adminArr.length() - 1)
                    val lastName = lastObj?.optString("name")?.trim().orEmpty()
                    if (lastName.isNotBlank() && lastName != city && lastName != locality && lastName != province) {
                        subPlace = lastName
                    }
                }

                val area = listOf(province, city, locality)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .takeLast(2)
                    .joinToString("")
                when {
                    area.isNotBlank() && subPlace.isNotBlank() -> "$area · $subPlace"
                    area.isNotBlank() -> area
                    subPlace.isNotBlank() -> subPlace
                    else -> null
                }?.take(32)
            }
        }.onSuccess { resolved ->
            Log.d(TAG, "5. BigDataCloud 解析结果: success=${!resolved.isNullOrBlank()}, address=$resolved")
        }.onFailure { err ->
            Log.w(TAG, "5. BigDataCloud 请求失败: ${err.message}")
        }.getOrNull()
    }

    private fun formatAddress(address: Address): String? {
        val city = address.locality?.takeIf { it.isNotBlank() }
            ?: address.adminArea?.takeIf { it.isNotBlank() }
        val district = address.subLocality?.takeIf { it.isNotBlank() && it != city }
        val street = address.thoroughfare?.takeIf { it.isNotBlank() }
        val feature = address.featureName?.takeIf {
            it.isNotBlank() &&
                    it != street &&
                    it != address.subThoroughfare &&
                    !it.all { ch -> ch.isDigit() }
        }

        val areaPart = listOfNotNull(city, district).joinToString("")
        val detailPart = feature ?: street

        val combined = when {
            areaPart.isNotBlank() && !detailPart.isNullOrBlank() -> "$areaPart · $detailPart"
            !detailPart.isNullOrBlank() -> detailPart
            areaPart.isNotBlank() -> areaPart
            else -> address.getAddressLine(0)?.takeIf { it.isNotBlank() }
        }
        return combined?.take(32)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
