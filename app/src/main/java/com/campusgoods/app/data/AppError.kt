package com.campusgoods.app.data

/**
 * Maps raw exceptions/messages to user-facing strings that reveal no internal details.
 */
object AppError {

    fun sanitize(e: Exception): String = sanitize(e.message)

    fun sanitize(raw: String?): String {
        if (raw == null) return GENERIC
        val lower = raw.lowercase()
        return when {
            lower.contains("invalid login credentials") ||
            lower.contains("invalid_credentials") ||
            lower.contains("wrong password") ||
            lower.contains("user not found") -> "邮箱或密码错误，请重试"

            lower.contains("email not confirmed") ||
            lower.contains("email_not_confirmed") ||
            lower.contains("confirm your email") -> "请先验证您的邮箱，再尝试登录"

            lower.contains("user already registered") ||
            lower.contains("already been registered") -> "该邮箱已注册，请直接登录"

            lower.contains("password") && lower.contains("weak") -> "密码强度不足，请使用更复杂的密码"

            lower.contains("rate limit") ||
            lower.contains("too many requests") -> "操作过于频繁，请稍后再试"

            lower.contains("network") ||
            lower.contains("timeout") ||
            lower.contains("connect") -> "网络连接失败，请检查网络后重试"

            lower.contains("jwt") ||
            lower.contains("token") ||
            lower.contains("session") -> "登录状态已过期，请重新登录"

            lower.contains("permission") ||
            lower.contains("rls") ||
            lower.contains("policy") ||
            lower.contains("row-level") -> "操作权限不足"

            lower.contains("unique") ||
            lower.contains("duplicate") -> "数据已存在，请勿重复提交"

            lower.contains("not found") ||
            lower.contains("does not exist") -> "请求的资源不存在"

            else -> GENERIC
        }
    }

    const val GENERIC = "操作失败，请稍后重试"
    const val NETWORK = "网络连接失败，请检查网络后重试"
    const val UNVERIFIED_EMAIL = "请先验证您的邮箱，再尝试登录"
    const val SIGN_UP_SUCCESS = "注册成功！请查收验证邮件并点击确认链接后登录"
}
