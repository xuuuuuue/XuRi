package com.infinite.xuri.network.dto

import com.google.gson.annotations.SerializedName

/**
 * 待办接口 DTO。后端为 snake_case，前端 UI 模型为 camelCase，
 * 统一用 @SerializedName 做字段映射（映射到 TodoItem 的逻辑在 Remote 层 Mappers.kt）。
 */
data class TodoCreateRequest(
    @SerializedName("user_id") val userId: String,
    @SerializedName("title") val title: String,
    @SerializedName("status") val status: String,
    @SerializedName("time_range") val timeRange: String,
    @SerializedName("date_label") val dateLabel: String?,
    @SerializedName("todo_date") val todoDate: String? = null,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null,
    @SerializedName("all_day") val allDay: Boolean = false,
    @SerializedName("category") val category: String,
    @SerializedName("priority") val priority: String,
    @SerializedName("notes") val notes: String?,
    @SerializedName("location") val location: String? = null,
    @SerializedName("custom_category_id") val customCategoryId: String?,
    @SerializedName("custom_category_label") val customCategoryLabel: String?,
    @SerializedName("custom_category_color_hex") val customCategoryColorHex: Long?,
    @SerializedName("is_featured") val isFeatured: Boolean = false,
    @SerializedName("show_on_home") val showOnHome: Boolean = false
)

data class TodoUpdateRequest(
    @SerializedName("title") val title: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("completed") val completed: Boolean? = null,
    @SerializedName("time_range") val timeRange: String? = null,
    @SerializedName("date_label") val dateLabel: String? = null,
    @SerializedName("todo_date") val todoDate: String? = null,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null,
    @SerializedName("all_day") val allDay: Boolean? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("priority") val priority: String? = null,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("location") val location: String? = null,
    @SerializedName("custom_category_id") val customCategoryId: String? = null,
    @SerializedName("custom_category_label") val customCategoryLabel: String? = null,
    @SerializedName("custom_category_color_hex") val customCategoryColorHex: Long? = null,
    @SerializedName("is_featured") val isFeatured: Boolean? = null,
    @SerializedName("show_on_home") val showOnHome: Boolean? = null
)

data class TodoResponseDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("user_id") val userId: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("completed") val completed: Boolean? = null,
    @SerializedName("time_range") val timeRange: String? = null,
    @SerializedName("date_label") val dateLabel: String? = null,
    @SerializedName("todo_date") val todoDate: String? = null,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null,
    @SerializedName("all_day") val allDay: Boolean? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("priority") val priority: String? = null,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("location") val location: String? = null,
    @SerializedName("custom_category_id") val customCategoryId: String? = null,
    @SerializedName("custom_category_label") val customCategoryLabel: String? = null,
    @SerializedName("custom_category_color_hex") val customCategoryColorHex: Long? = null,
    @SerializedName("is_featured") val isFeatured: Boolean? = null,
    @SerializedName("show_on_home") val showOnHome: Boolean? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)
