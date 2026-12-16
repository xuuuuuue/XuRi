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

object DeviceLocationHelper {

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

    /**
     * 通过系统 LocationManager 获取真实经纬度，并依次尝试系统 Geocoder 与在线逆地理编码接口转成真实附近地址。
     */
    suspend fun fetchCurrentAddress(context: Context): Result<String> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) {
            return@withContext Result.failure(SecurityException("请先授予定位权限"))
        }
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext Result.failure(IllegalStateException("当前设备不支持定位服务"))

        if (!LocationManagerCompat.isLocationEnabled(locationManager)) {
            return@withContext Result.failure(IllegalStateException("请先开启手机位置信息（GPS / 定位服务）"))
        }

        val location = resolveCurrentOrLastLocation(context, locationManager)
            ?: return@withContext Result.failure(IllegalStateException("暂未获取到位置信息，请确认信号良好后重试"))

        val addressText = reverseGeocode(context, location.latitude, location.longitude)
        Result.success(addressText)
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveCurrentOrLastLocation(
        context: Context,
        locationManager: LocationManager
    ): Location? {
        // 1. 优先检查 2 分钟内的最近缓存位置，兼顾速度与实时性
        val freshCutoffMs = 2 * 60 * 1000L
        val recentCached = bestLastKnownLocation(locationManager)?.takeIf {
            System.currentTimeMillis() - it.time <= freshCutoffMs
        }
        if (recentCached != null) {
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

        if (candidateProviders.isNotEmpty()) {
            val concurrentLocation = withTimeoutOrNull(3_500L) {
                coroutineScope {
                    val channel = Channel<Location?>(capacity = candidateProviders.size)
                    candidateProviders.forEach { provider ->
                        launch {
                            val loc = requestSingleLocation(context, locationManager, provider)
                            channel.trySend(loc)
                        }
                    }
                    var resolved: Location? = null
                    repeat(candidateProviders.size) {
                        val candidate = channel.receive()
                        if (candidate != null) {
                            resolved = candidate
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
        }

        // 3. 实时定位超时（如室内弱 GPS 场景），回退系统最近一次已知位置
        return bestLastKnownLocation(locationManager)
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
        }.onFailure {
            if (cont.isActive) {
                cont.resume(null)
            }
        }
    }

    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String {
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
        if (!onlineAddress.isNullOrBlank()) {
            return onlineAddress
        }

        // 3. 全部逆编码失败（如纯离线）时回退经纬度
        return String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
    }

    private suspend fun reverseGeocodeWithAndroidGeocoder(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        if (!Geocoder.isPresent()) return null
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
                                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                                    }

                                    override fun onError(errorMessage: String?) {
                                        if (cont.isActive) cont.resume(null)
                                    }
                                }
                            )
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }
                        .getOrNull()
                }
            }
        } ?: return null

        return formatAddress(address)
    }

    private suspend fun reverseGeocodeWithNominatim(
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1&accept-language=zh-CN",
                latitude,
                longitude
            )
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "XuRiJournal/1.0 (Android)")
                .build()
            httpClient.newCall(request).execute().use { response ->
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
        }.getOrNull()
    }

    private suspend fun reverseGeocodeWithBigDataCloud(
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(
                Locale.US,
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.6f&longitude=%.6f&localityLanguage=zh",
                latitude,
                longitude
            )
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { response ->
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
