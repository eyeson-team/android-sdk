package com.eyeson.sdk.model.meeting.incoming

import com.eyeson.sdk.model.api.ImageSourceDto
import com.eyeson.sdk.model.local.meeting.ImageSourceUpdateLocal
import com.eyeson.sdk.model.meeting.base.MeetingBaseMessageDto
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class ImageSourceUpdateDto(
    @SerialName("type") override val type: String,
    @SerialName("image_sources") val imageSources: List<ImageSourceDto>,
) : MeetingBaseMessageDto {
    override fun toLocal(): ImageSourceUpdateLocal {
        return ImageSourceUpdateLocal(imageSources.map { it.toLocal() })
    }
}
