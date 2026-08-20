package com.example.tourapp.ui.ar

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember

@Composable
fun rememberARLocationLauncher(): () -> Unit {
    val context = LocalContext.current
    
    return remember {
        {
            val intent = Intent(context, ARLocationActivity::class.java)
            context.startActivity(intent)
        }
    }
}