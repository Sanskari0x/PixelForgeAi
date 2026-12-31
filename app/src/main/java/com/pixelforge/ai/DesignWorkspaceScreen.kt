package com.pixelforge.ai

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import android.net.Uri

/** Named entry point for the full-screen poster editor workspace. */
@Composable
fun DesignWorkspaceScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    initialImageUri: Uri? = null,
    onInitialImageConsumed: () -> Unit = {}
) {
    CreateStudioScreen(
        modifier = modifier,
        onBack = onBack,
        initialImageUri = initialImageUri,
        onInitialImageConsumed = onInitialImageConsumed
    )
}
