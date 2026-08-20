package com.example.tourapp.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/**
 * Composable that handles back button for dialogs and modal screens.
 * This should be used inside dialogs to ensure proper back button behavior.
 */
@Composable
fun DialogBackHandler(
    onBackPressed: () -> Unit
) {
    BackHandler {
        onBackPressed()
    }
}





