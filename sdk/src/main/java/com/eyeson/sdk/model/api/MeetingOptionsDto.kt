package com.eyeson.sdk.model.api


import com.eyeson.sdk.model.local.api.LayoutFitting
import com.eyeson.sdk.model.local.api.MeetingOptions
import com.eyeson.sdk.serializer.LayoutMapOrNullSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

@Serializable
internal data class MeetingOptionsDto(
    @SerialName("background_color")
    val backgroundColor: String,
    @SerialName("broadcast_available")
    val broadcastAvailable: Boolean,
    @SerialName("custom_fields")
    val customFields: Map<String, String>?,
    @SerialName("exit_url")
    val exitUrl: String?,
    @SerialName("kick_available")
    val kickAvailable: Boolean,
    @SerialName("layout")
    val layout: String,
    @SerialName("layout_available")
    val layoutAvailable: Boolean,
    @SerialName("layout_map")
    @Serializable(with = LayoutMapOrNullSerializer::class)
    val layoutMap: List<List<JsonPrimitive>>?,
    @SerialName("layout_name")
    val layoutName: String?,
    @SerialName("layout_users")
    val layoutUsers: List<String>?,
    @SerialName("lock_available")
    val lockAvailable: Boolean,
    @SerialName("reaction_available")
    val reactionAvailable: Boolean,
    @SerialName("recording_available")
    val recordingAvailable: Boolean,
    @SerialName("sfu_mode")
    val sfuMode: String,
    @SerialName("show_label")
    val showLabel: Boolean,
    @SerialName("show_names")
    val showNames: Boolean,
    @SerialName("suggest_guest_names")
    val suggestGuestNames: Boolean,
    @SerialName("voice_activation")
    val voiceActivation: Boolean,
    @SerialName("widescreen")
    val widescreen: Boolean,
) {
    fun toLocal() = MeetingOptions(
        backgroundColor = backgroundColor,
        broadcastAvailable = broadcastAvailable,
        customFields = customFields?: emptyMap(),
        exitUrl = exitUrl,
        kickAvailable = kickAvailable,
        layout = layout,
        layoutAvailable = layoutAvailable,
        layoutMap = layoutMap?.mapNotNull { it.toLayoutMapEntry() } ?: emptyList(),
        layoutName = layoutName,
        layoutUsers = layoutUsers ?: emptyList(),
        lockAvailable = lockAvailable,
        reactionAvailable = reactionAvailable,
        recordingAvailable = recordingAvailable,
        sfuMode = sfuMode,
        showLabel = showLabel,
        showNames = showNames,
        suggestGuestNames = suggestGuestNames,
        voiceActivation = voiceActivation,
        widescreen = widescreen
    )
}

// [x, y, width, height] plus an optional fitting; anything else isn't a complete spot.
private fun List<JsonPrimitive>.toLayoutMapEntry(): MeetingOptions.LayoutMapEntry? {
    if (size !in 4..5) {
        return null
    }
    val (x, y, width, height) = take(4).map { it.intOrNull ?: return null }
    return MeetingOptions.LayoutMapEntry(
        x = x,
        y = y,
        width = width,
        height = height,
        fitting = LayoutFitting.fromApiValue(getOrNull(4)?.contentOrNull)
    )
}

