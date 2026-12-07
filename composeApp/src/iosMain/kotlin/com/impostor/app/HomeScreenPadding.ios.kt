package com.impostor.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal actual fun homeScreenWindowInsets(): WindowInsets =
    WindowInsets.statusBars.union(WindowInsets.displayCutout)

@Suppress("UNUSED_PARAMETER")
internal actual fun homeScreenBottomPadding(defaultPadding: Dp): Dp = 0.dp
