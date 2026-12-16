package com.infinite.xuri.network.dto

import com.google.gson.annotations.SerializedName

/** 日记接口 DTO（snake_case，映射到 JournalEntry 的逻辑在 Remote 层 Mappers.kt）。 */
data class JournalCreateRequest(
    @SerializedName("user_id") val userId: String,
    @SerializedName("title") val title: String,
    @SerializedName("content") val content: String,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("mood") val mood: String? = null,
    @SerializedName("mood_tag") val moodTag: String? = null,
    @SerializedName("weather_tag") val weatherTag: String? = null,
    @SerializedName("tags") val tags: List<String>? = null,
    @SerializedName("location") val location: String? = null
)

data class JournalUpdateRequest(
    @SerializedName("title") val title: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("mood") val mood: String? = null,
    @SerializedName("mood_tag") val moodTag: String? = null,
    @SerializedName("weather_tag") val weatherTag: String? = null,
    @SerializedName("tags") val tags: List<String>? = null,
    @SerializedName("location") val location: String? = null
)

data class JournalResponseDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("user_id") val userId: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("mood") val mood: String? = null,
    @SerializedName("mood_tag") val moodTag: String? = null,
    @SerializedName("weather_tag") val weatherTag: String? = null,
    @SerializedName("tags") val tags: List<String>? = null,
    @SerializedName("location") val location: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)
