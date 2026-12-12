package com.impostor.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal actual fun homeScreenWindowInsets(): WindowInsets =
    WindowInsets.systemBars.union(WindowInsets.displayCutout)

@Suppress("UNUSED_PARAMETER")
internal actual fun homeScreenBottomPadding(defaultPadding: Dp): Dp = 2.dp
