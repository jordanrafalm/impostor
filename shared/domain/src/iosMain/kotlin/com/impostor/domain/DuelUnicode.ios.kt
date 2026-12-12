package com.impostor.domain

import platform.Foundation.NSString
import platform.Foundation.precomposedStringWithCanonicalMapping

internal actual fun normalizeDuelUnicode(text: String): String =
    (text as NSString).precomposedStringWithCanonicalMapping
