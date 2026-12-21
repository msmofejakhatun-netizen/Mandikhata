package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AppConfigDto(
    val id: String = "android",
    @Json(name = "latest_version_code") val latestVersionCode: Int = 1,
    @Json(name = "latest_version_name") val latestVersionName: String = "1.0.0",
    @Json(name = "min_supported_version_code") val minSupportedVersionCode: Int = 1,
    @Json(name = "apk_download_url") val apkDownloadUrl: String = "",
    @Json(name = "release_notes") val releaseNotes: String? = "Naye features aur bug fixes",
    @Json(name = "force_update") val forceUpdate: Boolean = false,
    @Json(name = "updated_at") val updatedAt: String? = null
)
