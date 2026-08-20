package com.example.tourapp.ui.ar

import android.util.Log
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.tourapp.ar.ARCoreGeospatialManager
import com.example.tourapp.ar.GeospatialPose
import com.example.tourapp.domain.model.Landmark
import com.google.ar.core.Config
import com.google.ar.core.Earth
import com.google.ar.core.Session
import com.google.ar.sceneform.ArSceneView
import com.google.ar.sceneform.AnchorNode
import com.google.ar.sceneform.rendering.ViewRenderable
import com.gorisse.thomas.sceneform.light.LightEstimationConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ARSceneGeospatialView(
    modifier: Modifier = Modifier,
    landmarks: List<Landmark> = emptyList(),
    onPoseUpdate: (GeospatialPose?) -> Unit = {},
    onVpsStatusChange: (Boolean) -> Unit = {},
    onError: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var geospatialManager by remember { mutableStateOf<ARCoreGeospatialManager?>(null) }
    var isInitialized by remember { mutableStateOf(false) }
    var arSceneView by remember { mutableStateOf<ArSceneView?>(null) }
    val anchorNodes = remember { mutableListOf<AnchorNode>() }

    // Initialize manager and attach ArSceneView session when created
    LaunchedEffect(Unit) {
        try {
            val manager = ARCoreGeospatialManager(context)
            geospatialManager = manager
            isInitialized = true
        } catch (e: Exception) {
            onError("Error initializing AR manager: ${e.message}")
            Log.e("ARSceneGeospatialView", "Manager init failed", e)
        }
    }

    // Lifecycle handling
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    try { arSceneView?.resume() } catch (e: Exception) { Log.e("ARSceneGeospatialView", "Resume error", e) }
                    geospatialManager?.resume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    geospatialManager?.pause()
                    try { arSceneView?.pause() } catch (e: Exception) { Log.e("ARSceneGeospatialView", "Pause error", e) }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    geospatialManager?.cleanup()
                    try {
                        anchorNodes.forEach { it.setParent(null) }
                        anchorNodes.clear()
                        arSceneView?.destroy()
                    } catch (e: Exception) { Log.e("ARSceneGeospatialView", "Destroy error", e) }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            geospatialManager?.cleanup()
            try {
                anchorNodes.forEach { it.setParent(null) }
                anchorNodes.clear()
                arSceneView?.destroy()
            } catch (e: Exception) { Log.e("ARSceneGeospatialView", "Cleanup error", e) }
            geospatialManager = null
        }
    }

    // Pose updates will be driven by ArSceneView's scene update listener once initialized

    Box(modifier = modifier) {
        if (isInitialized) {
            AndroidView(
                factory = { ctx ->
                    val view = ArSceneView(ctx)
                    try {
                        // Use a standard ARCore session so ArSceneView manages the camera internally
                        val session = Session(ctx)
                        val config = Config(session).apply {
                            geospatialMode = Config.GeospatialMode.ENABLED
                            updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                            lightEstimationMode = Config.LightEstimationMode.DISABLED
                        }
                        session.configure(config)
                        // Attach session to ArSceneView
                        try {
                            // Prefer setupSession when available
                            val setup = ArSceneView::class.java.getMethod("setupSession", Session::class.java)
                            setup.invoke(view, session)
                            Log.d("ARSceneGeospatialView", "ArSceneView.setupSession invoked")
                        } catch (noMethod: Throwable) {
                            try {
                                view.session = session
                                Log.d("ARSceneGeospatialView", "ArSceneView.session assigned directly")
                            } catch (assignErr: Throwable) {
                                Log.e("ARSceneGeospatialView", "Failed to attach session to ArSceneView", assignErr)
                            }
                        }
                        // Resume rendering after session attachment
                        try { view.resume() } catch (e: Exception) { Log.e("ARSceneGeospatialView", "ArSceneView resume failed", e) }

                        geospatialManager?.attachExternalSession(session)

                        // Create Earth anchors for landmarks
                        val earth = session.earth
                        if (earth != null && earth.earthState == Earth.EarthState.ENABLED) {
                            landmarks.forEach { lm ->
                                val altitude = lm.altitude ?: 0.0
                                val q = floatArrayOf(0f, 0f, 0f, 1f)
                                try {
                                    val anchor = earth.createAnchor(lm.latitude, lm.longitude, altitude, q)
                                    val anchorNode = AnchorNode(anchor)
                                    anchorNodes.add(anchorNode)
                                    view.scene.addChild(anchorNode)

                                    ViewRenderable.builder()
                                        .setView(ctx, TextView(ctx).apply {
                                            text = lm.name
                                            setBackgroundColor(0x66000000)
                                            setTextColor(0xFFFFFFFF.toInt())
                                            setPadding(12, 8, 12, 8)
                                        })
                                        .build()
                                        .thenAccept { renderable ->
                                            try { anchorNode.renderable = renderable } catch (_: Exception) {}
                                        }
                                } catch (e: Exception) {
                                    Log.w("ARSceneGeospatialView", "Anchor creation failed for ${lm.name}", e)
                                }
                            }
                        } else {
                            Log.w("ARSceneGeospatialView", "Earth not enabled; skipping anchors")
                        }

                        // Drive pose updates from the scene. Avoid calling session.update() twice.
                        view.scene.addOnUpdateListener {
                            try {
                                val s = view.session
                                val e = s?.earth
                                val vpsEnabled = e?.earthState == Earth.EarthState.ENABLED
                                onVpsStatusChange(vpsEnabled)

                                val cameraPose = e?.cameraGeospatialPose
                                if (cameraPose != null) {
                                    val pose = GeospatialPose(
                                        latitude = cameraPose.latitude,
                                        longitude = cameraPose.longitude,
                                        altitude = cameraPose.altitude,
                                        heading = cameraPose.heading,
                                        accuracy = cameraPose.horizontalAccuracy.toFloat(),
                                        isVpsAvailable = vpsEnabled
                                    )
                                    onPoseUpdate(pose)
                                }
                            } catch (updateErr: Exception) {
                                Log.w("ARSceneGeospatialView", "Scene update listener error", updateErr)
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("ARSceneGeospatialView", "Failed to init ArSceneView", e)
                        onError("Failed to init ArSceneView: ${e.message}")
                    }
                    arSceneView = view
                    view
                },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}
