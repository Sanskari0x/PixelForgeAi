package com.pixelforge.ai

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Named entry point for the full-screen poster editor workspace. */
@Composable
fun DesignWorkspaceScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    CreateStudioScreen(modifier = modifier, onBack = onBack)
}
