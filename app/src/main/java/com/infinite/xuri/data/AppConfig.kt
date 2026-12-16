package com.infinite.xuri.data

/**
 * 数据源分流相关常量。
 * 当前测试用户 ID：后端 todo / journal 接口以 {user_id} 为路径参数做数据隔离，
 * 前端不做登录，联调时可在此切换 user_01 / user_02 验证不同用户数据互不影响。
 */
object AppConfig {
    const val CURRENT_USER_ID = "user_01"
}
