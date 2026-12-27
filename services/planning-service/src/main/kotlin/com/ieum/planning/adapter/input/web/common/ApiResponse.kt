package com.ieum.planning.adapter.input.web.common

data class ApiResponse<out T>(
    val success: Boolean,
    val data: T?,
    val error: ApiError?,
) {
    companion object {
        fun <T> success(data: T): ApiResponse<T> = ApiResponse(success = true, data = data, error = null)

        fun failure(
            code: String,
            message: String,
        ): ApiResponse<Nothing> = ApiResponse(success = false, data = null, error = ApiError(code, message))
    }
}

data class ApiError(
    val code: String,
    val message: String,
)
