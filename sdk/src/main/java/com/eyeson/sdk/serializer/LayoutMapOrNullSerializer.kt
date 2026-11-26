package com.eyeson.sdk.serializer

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonPrimitive

/**
 * `layout_map` spots mix numbers with an optional fitting string, e.g. `[0, 0, 640, 720, "cover"]`.
 * A map in any other shape decodes to `null` instead of failing the enclosing options.
 */
internal object LayoutMapOrNullSerializer :
    KSerializer<List<List<JsonPrimitive>>?> by NullOnDataMismatchSerializer(
        ListSerializer(ListSerializer(JsonPrimitive.serializer()))
    )
