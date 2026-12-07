package com.eyeson.sdk.model.api

import com.eyeson.sdk.model.local.api.ImageSource
import com.eyeson.sdk.model.local.api.LayoutFitting
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
internal data class ImageSourceDto(
    @SerialName("image_source_id") val imageSourceId: String?,
    @SerialName("name") val name: String?,
    @SerialName("url") val url: String?,
    @SerialName("content_type") val contentType: String?,
    @SerialName("object_fit") val objectFit: String?,
    @SerialName("refresh_interval") val refreshInterval: Double?,
) {
    fun toLocal(): ImageSource {
        return ImageSource(
            imageSourceId = imageSourceId,
            name = name,
            url = url,
            contentType = contentType,
            objectFit = LayoutFitting.fromApiValue(objectFit?.lowercase()),
            refreshIntervalSeconds = refreshInterval?.roundToInt() ?: 0,
        )
    }
}
