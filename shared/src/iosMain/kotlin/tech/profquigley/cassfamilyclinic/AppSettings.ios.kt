package tech.profquigley.cassfamilyclinic

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

// The iOS simulator reaches the host machine's localhost directly. The local dev server
// speaks plain HTTP, which App Transport Security allows for localhost.
@OptIn(ExperimentalNativeApi::class)
internal actual val platformServerURL: String?
    get() = if (Platform.isDebugBinary) "http://localhost:5050/" else null
