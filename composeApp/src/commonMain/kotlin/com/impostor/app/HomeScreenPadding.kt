package com.impostor.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

@Composable
internal expect fun homeScreenWindowInsets(): WindowInsets

internal expect fun homeScreenBottomPadding(defaultPadding: Dp): Dp
