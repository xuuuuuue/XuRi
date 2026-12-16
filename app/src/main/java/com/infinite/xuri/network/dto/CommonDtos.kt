package com.infinite.xuri.network.dto

import com.google.gson.annotations.SerializedName

/** DELETE 接口统一返回体。 */
data class DeleteResponseDto(
    @SerializedName("success") val success: Boolean? = null,
    @SerializedName("deleted_id") val deletedId: String? = null,
    @SerializedName("message") val message: String? = null
)

/** 健康检查返回体。 */
data class HealthResponseDto(
    @SerializedName("status") val status: String? = null,
    @SerializedName("service") val service: String? = null,
    @SerializedName("firebase_connected") val firebaseConnected: Boolean? = null
)
