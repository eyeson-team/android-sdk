package com.eyeson.sdk.model.local.meeting

import com.eyeson.sdk.model.local.api.ImageSource
import com.eyeson.sdk.model.local.base.LocalBaseCommand

internal data class ImageSourceUpdateLocal(val imageSources: List<ImageSource>) : LocalBaseCommand
