package com.impostor.domain

import java.text.Normalizer

internal actual fun normalizeDuelUnicode(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC)
