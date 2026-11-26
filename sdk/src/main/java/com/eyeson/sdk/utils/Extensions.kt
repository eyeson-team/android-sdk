package com.eyeson.sdk.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.launch

internal fun <T> Flow<T>.collectIn(
    scope: CoroutineScope,
    block: suspend (value: T) -> Unit
) {
    scope.launch {
        buffer().collect {
            block(it)
        }
    }
}

/**
 * The signaling ID of a message's sender. Messages sent through the API carry a legacy SIP ID
 * instead, e.g. `623b195ec77b9700102f380c@integrations.visocon.com`.
 */
internal fun String.toSignalingId(): String = substringBefore('@')