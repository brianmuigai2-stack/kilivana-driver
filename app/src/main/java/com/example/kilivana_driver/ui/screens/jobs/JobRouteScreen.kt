package com.example.kilivana_driver.ui.screens.jobs

import android.graphics.Bitmap
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.kilivana_driver.data.model.Job
import com.example.kilivana_driver.data.model.TripStage
import com.example.kilivana_driver.data.routing.RouteRepository
import com.example.kilivana_driver.ui.components.KilivanaButton
import com.example.kilivana_driver.ui.screens.map.CarMarker
import com.example.kilivana_driver.ui.screens.map.GeoPoint
import com.example.kilivana_driver.ui.screens.map.HeadingTracker
import com.example.kilivana_driver.ui.screens.map.rememberUserLocation
import com.example.kilivana_driver.ui.theme.KilivanaAmber
import com.example.kilivana_driver.ui.theme.KilivanaAmberTint
import com.example.kilivana_driver.ui.theme.KilivanaGreen
import com.example.kilivana_driver.ui.theme.KilivanaGreenCard
import com.example.kilivana_driver.ui.theme.KilivanaNotificationRed
import com.example.kilivana_driver.ui.theme.KilivanaTextMuted
import com.example.kilivana_driver.ui.theme.KilivanaTextPrimary
import com.example.kilivana_driver.ui.theme.KilivanaTheme
import com.example.kilivana_driver.ui.theme.KilivanaWhite
import coil.compose.AsyncImage
import com.mapbox.geojson.Point
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.MapInitOptions
import com.mapbox.maps.MapView
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.layers.properties.generated.IconAnchor
import com.mapbox.maps.extension.style.layers.properties.generated.LineJoin
import com.mapbox.maps.extension.style.layers.properties.generated.TextAnchor
import com.mapbox.maps.plugin.Plugin
import com.mapbox.maps.plugin.annotation.AnnotationConfig
import com.mapbox.maps.plugin.annotation.AnnotationPlugin
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManager
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationOptions
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationManager
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationOptions
import com.mapbox.maps.plugin.annotation.generated.createPointAnnotationManager
import com.mapbox.maps.plugin.annotation.generated.createPolylineAnnotationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class UiTripStage { HEADING_TO_PICKUP, IN_TRANSIT, DELIVERED }

private enum class TripStepIndex {
    HEADING_TO_PICKUP, ARRIVED_AT_PICKUP, PICKED_UP, IN_TRANSIT, DELIVERED
}

private fun isStepDone(current: TripStepIndex, step: TripStepIndex): Boolean =
    current.ordinal > step.ordinal

private const val FARMER_GREEN = 0xFF2E7D32.toInt()
private const val BUYER_RED = 0xFFE53935.toInt()
private const val ROUTE_LINE = 0xFF1F6B2E.toInt()
private const val PREVIEW_LINE = 0xFF8A94A6.toInt()
private const val ROUTE_CAMERA_PITCH = 45.0

/** Shows the active trip map, tracking history and pickup/delivery controls, forwarding completion to the caller. */
@Composable
fun JobRouteScreen(
    job: Job,
    onBack: () -> Unit,
    onDeliveryComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tripViewModel: TripViewModel = viewModel()

    // Initialize the ViewModel with the job
    LaunchedEffect(job.id) {
        tripViewModel.initialize(job)
        tripViewModel.startTrip()
    }

    // Collect state from ViewModel
    val tripStage by tripViewModel.tripStage.collectAsStateWithLifecycle()
    val backendStatus by tripViewModel.backendStatusString.collectAsStateWithLifecycle()
    val isBusy by tripViewModel.isBusy.collectAsStateWithLifecycle()
    val lastError by tripViewModel.lastError.collectAsStateWithLifecycle()
    val routePoints by tripViewModel.routePoints.collectAsStateWithLifecycle()
    val usingEstimatedRoute by tripViewModel.usingEstimatedRoute.collectAsStateWithLifecycle()
    val distanceLabel by tripViewModel.distanceLabel.collectAsStateWithLifecycle()
    val isSubmittingProof by tripViewModel.isSubmittingProof.collectAsStateWithLifecycle()
    val proofError by tripViewModel.proofError.collectAsStateWithLifecycle()
    val proofFiled by tripViewModel.proofFiled.collectAsStateWithLifecycle()
    val isVerifyingOtp by tripViewModel.isVerifyingOtp.collectAsStateWithLifecycle()
    val otpError by tripViewModel.otpError.collectAsStateWithLifecycle()
    val otpVerified by tripViewModel.otpVerified.collectAsStateWithLifecycle()

    var evidencePhotoUri by remember(job.id) { mutableStateOf<Uri?>(null) }
    val pickEvidencePhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) evidencePhotoUri = uri }
    val takeEvidencePhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val file = context.cacheDir.resolve("delivery-evidence-${job.id}-${System.currentTimeMillis()}.jpg")
            file.outputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output) }
            evidencePhotoUri = Uri.fromFile(file)
        }
    }

    // Convert backend TripStage to UI stage
    val uiStage = remember { mutableStateOf(UiTripStage.HEADING_TO_PICKUP) }
    var hasFramedRoute by remember { mutableStateOf(false) }
    var isCameraFollowing by remember { mutableStateOf(true) }
    LaunchedEffect(tripStage) {
        uiStage.value = when (tripStage) {
            com.example.kilivana_driver.data.model.TripStage.HEADING_TO_PICKUP -> UiTripStage.HEADING_TO_PICKUP
            com.example.kilivana_driver.data.model.TripStage.IN_TRANSIT -> UiTripStage.IN_TRANSIT
            com.example.kilivana_driver.data.model.TripStage.DELIVERED -> UiTripStage.DELIVERED
            com.example.kilivana_driver.data.model.TripStage.CANCELLED -> UiTripStage.DELIVERED
            else -> UiTripStage.HEADING_TO_PICKUP
        }
        // Reset framing when stage changes so it re-frames for the new route
        hasFramedRoute = false
        isCameraFollowing = true
    }

    // GPS location stream
    val location by rememberUserLocation(enabled = true)

    // Fixed points
    val pickupPoint = remember(job.id) { GeoPoint(job.pickupLat, job.pickupLon) }
    val dropoffPoint = remember(job.id) { GeoPoint(job.dropoffLat, job.dropoffLon) }
    val targetPoint = tripViewModel.targetGeoPoint ?: when (uiStage.value) {
        UiTripStage.HEADING_TO_PICKUP -> pickupPoint
        UiTripStage.IN_TRANSIT -> dropoffPoint
        UiTripStage.DELIVERED -> dropoffPoint
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        MapView(context, MapInitOptions(context))
    }
    var styleLoaded by remember { mutableStateOf(false) }
    var routeMapAnnotations by remember { mutableStateOf<RouteMapAnnotations?>(null) }
    val carMarker = remember { CarMarker() }

    DisposableEffect(mapView) {
        mapView.getMapboxMap().loadStyleUri(Style.STANDARD) {
            styleLoaded = true
            val center = Point.fromLngLat(pickupPoint.longitude, pickupPoint.latitude)
            mapView.getMapboxMap().setCamera(
                CameraOptions.Builder()
                    .center(center)
                    .zoom(12.0)
                    .pitch(30.0)
                    .build()
            )
        }

        onDispose {
            mapView.onDestroy()
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }

        // Any touch on the map means the user wants to control the camera
        // manually — stop auto-following so zoom/pan isn't overridden by GPS.
        val touchListener = View.OnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                isCameraFollowing = false
            }
            false
        }
        mapView.setOnTouchListener(touchListener)

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.setOnTouchListener(null)
            mapView.onStop()
        }
    }

    // Heading tracker for vehicle rotation
    val headingTracker = remember { HeadingTracker() }

    // Preview route (farmer -> buyer) fetched once
    var previewRouteToBuyer by remember { mutableStateOf<List<GeoPoint>?>(null) }
    LaunchedEffect(job.id) {
        val result = withContext(Dispatchers.IO) {
            RouteRepository.fetchRoute(pickupPoint, dropoffPoint)
        }
        previewRouteToBuyer = result.points
        if (!result.isRealRoute) tripViewModel._usingEstimatedRoute.value = true
    }

    // Forward GPS updates to ViewModel
    LaunchedEffect(location) {
        location?.let { tripViewModel.onLocationUpdate(it) }
    }

    LaunchedEffect(styleLoaded, mapView) {
        if (!styleLoaded || routeMapAnnotations != null) return@LaunchedEffect
        val annotationPlugin = mapView.getPlugin<AnnotationPlugin>(Plugin.MAPBOX_ANNOTATION_PLUGIN_ID)
            ?: return@LaunchedEffect
        routeMapAnnotations = RouteMapAnnotations(
            stopPointManager = annotationPlugin.createPointAnnotationManager(AnnotationConfig()),
            vehiclePointManager = annotationPlugin.createPointAnnotationManager(AnnotationConfig()),
            lineManager = annotationPlugin.createPolylineAnnotationManager(AnnotationConfig())
        ).also { carMarker.bind(it.vehiclePointManager) }
    }

    DisposableEffect(routeMapAnnotations) {
        val annotations = routeMapAnnotations ?: return@DisposableEffect onDispose {}
        onDispose {
            carMarker.cancel()
            annotations.destroy()
        }
    }

    // Draw pickup and dropoff points
    LaunchedEffect(routeMapAnnotations, pickupPoint, dropoffPoint) {
        routeMapAnnotations?.drawPoints(
            pickupPoint = pickupPoint,
            dropoffPoint = dropoffPoint
        )
    }

    LaunchedEffect(routeMapAnnotations, routePoints, previewRouteToBuyer) {
        routeMapAnnotations?.drawLines(
            activeRoute = routePoints,
            previewRoute = previewRouteToBuyer
        )
    }

    // Update car marker position and heading
    LaunchedEffect(location, tripViewModel) {
        val fix = location ?: return@LaunchedEffect
        val vehiclePos = GeoPoint(fix.latitude, fix.longitude)
        val heading = headingTracker.update(fix, targetPoint)
        tripViewModel.setCurrentHeading(heading)
        carMarker.update(vehiclePos.toMapboxPoint(), heading)
    }

    LaunchedEffect(location, uiStage.value) {
        val fix = location ?: return@LaunchedEffect
        val target = targetPoint

        if (isCameraFollowing) {
            mapView.getMapboxMap().setCamera(
                CameraOptions.Builder()
                    .center(Point.fromLngLat(fix.longitude, fix.latitude))
                    .zoom(15.0)
                    .pitch(ROUTE_CAMERA_PITCH)
                    .build()
            )

            if (!hasFramedRoute) {
                mapView.getMapboxMap().setCamera(
                    CameraOptions.Builder()
                        .center(Point.fromLngLat((fix.longitude + target.longitude) / 2.0, (fix.latitude + target.latitude) / 2.0))
                        .zoom(12.5)
                        .pitch(ROUTE_CAMERA_PITCH)
                        .build()
                )
                hasFramedRoute = true
            }
        }
    }

    var showOtpDialog by remember { mutableStateOf(false) }
    var showProofDialog by remember { mutableStateOf(false) }

    LaunchedEffect(proofFiled) {
        if (proofFiled) onDeliveryComplete()
    }

    LaunchedEffect(job.id, otpVerified) {
        if (otpVerified && showOtpDialog) {
            showOtpDialog = false
            showProofDialog = true
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        // Top bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(2.dp, CircleShape)
                        .clip(CircleShape)
                        .background(KilivanaWhite)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = KilivanaTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .shadow(2.dp, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .background(KilivanaWhite)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "En Route",
                        modifier = Modifier.weight(1f),
                        color = KilivanaTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = distanceLabel, color = KilivanaTextMuted, fontSize = 13.sp)
                }
            }

            if (usingEstimatedRoute) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .align(Alignment.Start)
                        .shadow(2.dp, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .background(KilivanaAmberTint)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = KilivanaAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Showing an estimated route (live roads unavailable)",
                        color = KilivanaAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            val tripError = proofError ?: lastError
            if (tripError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .align(Alignment.Start)
                        .shadow(2.dp, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .background(KilivanaNotificationRed.copy(alpha = 0.1f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = KilivanaNotificationRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tripError,
                        color = KilivanaNotificationRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Recenter button (top-right), only shown when not already following
        if (!isCameraFollowing) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(2.dp, CircleShape)
                        .clip(CircleShape)
                        .background(KilivanaWhite)
                        .clickable(onClick = {
                            isCameraFollowing = true
                            hasFramedRoute = true
                            location?.let { fix ->
                                mapView.getMapboxMap().setCamera(
                                    CameraOptions.Builder()
                                        .center(Point.fromLngLat(fix.longitude, fix.latitude))
                                        .zoom(15.0)
                                        .pitch(ROUTE_CAMERA_PITCH)
                                        .build()
                                )
                            }
                        }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "Recenter on my location",
                        tint = KilivanaTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Bottom status card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(KilivanaWhite)
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            Text(
                text = job.id,
                color = KilivanaTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Granular 5-step progress: Heading to Pickup -> Arrived at Pickup -> Picked Up -> In Transit -> Delivered
            val stepLabel = backendStatus?.trim()?.lowercase() ?: ""
            val stepCurrent = when {
                stepLabel == "en_route_to_pickup" -> TripStepIndex.HEADING_TO_PICKUP
                stepLabel == "arrived_at_pickup" -> TripStepIndex.ARRIVED_AT_PICKUP
                stepLabel == "picked_up" -> TripStepIndex.PICKED_UP
                stepLabel == "in_transit" || stepLabel == "arrived_at_destination" -> TripStepIndex.IN_TRANSIT
                stepLabel == "delivered" || stepLabel == "completed" || stepLabel == "otp_verified" -> TripStepIndex.DELIVERED
                else -> TripStepIndex.HEADING_TO_PICKUP
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                TripStep(
                    label = "Heading to\nPickup",
                    done = isStepDone(stepCurrent, TripStepIndex.HEADING_TO_PICKUP),
                    current = stepCurrent == TripStepIndex.HEADING_TO_PICKUP,
                    modifier = Modifier.weight(1f)
                )
                TripStep(
                    label = "Arrived at\nPickup",
                    done = isStepDone(stepCurrent, TripStepIndex.ARRIVED_AT_PICKUP),
                    current = stepCurrent == TripStepIndex.ARRIVED_AT_PICKUP,
                    modifier = Modifier.weight(1f)
                )
                TripStep(
                    label = "Picked\nUp",
                    done = isStepDone(stepCurrent, TripStepIndex.PICKED_UP),
                    current = stepCurrent == TripStepIndex.PICKED_UP,
                    modifier = Modifier.weight(1f)
                )
                TripStep(
                    label = "In Transit",
                    done = isStepDone(stepCurrent, TripStepIndex.IN_TRANSIT),
                    current = stepCurrent == TripStepIndex.IN_TRANSIT,
                    modifier = Modifier.weight(1f)
                )
                TripStep(
                    label = "Delivered",
                    done = false,
                    current = stepCurrent == TripStepIndex.DELIVERED,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            Spacer(modifier = Modifier.height(4.dp))

            // Action button: always shows one step-ahead action based on current trip stage
            val isBusyOrSubmitting = isBusy || isSubmittingProof

            val buttonConfig: Pair<String, () -> Unit>? = when (tripStage) {
                TripStage.HEADING_TO_PICKUP -> {
                    val statusLabel = backendStatus?.trim()?.lowercase() ?: ""
                    if (statusLabel == "arrived_at_pickup") {
                        "Confirm Picked Up" to { tripViewModel.advanceToPickedUpStep() }
                    } else if (statusLabel == "en_route_to_pickup") {
                        "Mark Arrived at Pickup" to { tripViewModel.advanceToArrivedAtPickup() }
                    } else if (statusLabel == "picked_up") {
                        "Start Transit" to { tripViewModel.advanceToInTransitStep() }
                    } else {
                        "Mark En Route to Pickup" to { tripViewModel.advanceToEnRouteToPickup() }
                    }
                }
                TripStage.IN_TRANSIT -> {
                    if (otpVerified) "Upload Delivery Evidence" to { showProofDialog = true }
                    else "Confirm Delivery (OTP)" to { showOtpDialog = true }
                }
                TripStage.DELIVERED -> {
                    if (otpVerified && !proofFiled) "Upload Delivery Evidence" to { showProofDialog = true }
                    else null
                }
                TripStage.CANCELLED -> null
                null -> {
                    val statusLabel = backendStatus?.trim()?.lowercase() ?: ""
                    if (
                        statusLabel == "accepted" ||
                        statusLabel == "assigned" ||
                        statusLabel == "heading_to_pickup" ||
                        statusLabel == "active" ||
                        statusLabel.isEmpty()
                    ) {
                        "Mark En Route to Pickup" to { tripViewModel.advanceToEnRouteToPickup() }
                    } else if (statusLabel == "en_route_to_pickup") {
                        "Mark Arrived at Pickup" to { tripViewModel.advanceToArrivedAtPickup() }
                    } else if (statusLabel == "arrived_at_pickup") {
                        "Confirm Picked Up" to { tripViewModel.advanceToPickedUpStep() }
                    } else if (statusLabel == "picked_up") {
                        "Start Transit" to { tripViewModel.advanceToInTransitStep() }
                    } else if (
                        statusLabel == "in_transit" ||
                        statusLabel == "arrived_at_destination"
                    ) {
                        if (otpVerified) "Upload Delivery Evidence" to { showProofDialog = true }
                        else "Confirm Delivery (OTP)" to { showOtpDialog = true }
                    } else {
                        null
                    }
                }
            }

            if (buttonConfig != null) {
                val (buttonText, buttonAction) = buttonConfig
                KilivanaButton(
                    text = buttonText,
                    onClick = buttonAction,
                    enabled = !isBusyOrSubmitting
                )
            }
        }
    }

    if (showOtpDialog) {
        OtpDialog(
            jobId = job.id,
            error = otpError,
            isVerifying = isVerifyingOtp,
            onConfirm = { entered ->
                tripViewModel.verifyDeliveryOtp(entered)
            },
            onDismiss = {
                if (!isVerifyingOtp) showOtpDialog = false
            }
        )
    }

    if (showProofDialog) {
        DeliveryProofDialog(
            isSubmitting = isSubmittingProof,
            error = proofError,
            photoUri = evidencePhotoUri,
            onPickPhoto = {
                pickEvidencePhoto.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onTakePhoto = { takeEvidencePhoto.launch(null) },
            onRemovePhoto = { evidencePhotoUri = null },
            onSubmit = { recipientName, signatureUrl ->
                tripViewModel.fileDeliveryProof(
                    recipientName = recipientName,
                    photoUri = evidencePhotoUri,
                    signatureUrl = signatureUrl
                )
            },
            onDismiss = {
                if (!isSubmittingProof) {
                    showProofDialog = false
                }
            }
        )
    }
}

private class RouteMapAnnotations(
    val stopPointManager: PointAnnotationManager,
    val vehiclePointManager: PointAnnotationManager,
    private val lineManager: PolylineAnnotationManager
) {
    private val pickupIcon by lazy { createCircleBitmap(FARMER_GREEN) }
    private val dropoffIcon by lazy { createCircleBitmap(BUYER_RED) }

    /** Replaces stop annotations with pickup and dropoff markers. */
    fun drawPoints(
        pickupPoint: GeoPoint,
        dropoffPoint: GeoPoint
    ) {
        stopPointManager.deleteAll()
        stopPointManager.create(
            PointAnnotationOptions()
                .withPoint(pickupPoint.toMapboxPoint())
                .withIconImage(pickupIcon)
                .withIconAnchor(IconAnchor.BOTTOM)
                .withTextField("Pickup")
                .withTextAnchor(TextAnchor.TOP)
                .withTextOffset(listOf(0.0, 0.4))
                .withTextSize(12.0)
                .withTextColor(FARMER_GREEN)
                .withTextHaloColor(android.graphics.Color.WHITE)
                .withTextHaloWidth(1.5)
        )
        stopPointManager.create(
            PointAnnotationOptions()
                .withPoint(dropoffPoint.toMapboxPoint())
                .withIconImage(dropoffIcon)
                .withIconAnchor(IconAnchor.BOTTOM)
                .withTextField("Dropoff")
                .withTextAnchor(TextAnchor.TOP)
                .withTextOffset(listOf(0.0, 0.4))
                .withTextSize(12.0)
                .withTextColor(BUYER_RED)
                .withTextHaloColor(android.graphics.Color.WHITE)
                .withTextHaloWidth(1.5)
        )
    }

    /** Replaces route lines with preview and active paths that each contain at least two points. */
    fun drawLines(
        activeRoute: List<GeoPoint>?,
        previewRoute: List<GeoPoint>?
    ) {
        lineManager.deleteAll()
        previewRoute?.takeIf { it.size >= 2 }?.let {
            lineManager.createPolyline(it, PREVIEW_LINE, width = 3.0, opacity = 0.55)
        }
        activeRoute?.takeIf { it.size >= 2 }?.let {
            lineManager.createPolyline(it, ROUTE_LINE, width = 5.0, opacity = 0.95)
        }
    }

    /** Releases the stop, vehicle and route annotation managers. */
    fun destroy() {
        stopPointManager.onDestroy()
        vehiclePointManager.onDestroy()
        lineManager.onDestroy()
    }

    /** Creates a route polyline with the supplied color, width and opacity, using rounded joins. */
    private fun PolylineAnnotationManager.createPolyline(
        points: List<GeoPoint>,
        color: Int,
        width: Double,
        opacity: Double
    ) {
        create(
            PolylineAnnotationOptions()
                .withPoints(points.map { it.toMapboxPoint() })
                .withLineColor(color)
                .withLineWidth(width)
                .withLineOpacity(opacity)
                .withLineJoin(LineJoin.ROUND)
        )
    }
}

/** Creates a circular marker bitmap with the supplied fill color and radius, a white border and a shadow. */
private fun createCircleBitmap(
    color: Int,
    radius: Float = 13f
): Bitmap {
    val size = 48
    val center = size / 2f
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.argb(45, 0, 0, 0)
        style = Paint.Style.FILL
    }

    canvas.drawCircle(center, center + 2f, radius + 2f, shadow)
    canvas.drawCircle(center, center, radius, fill)
    canvas.drawCircle(center, center, radius, stroke)
    return bitmap
}

@Composable
private fun OtpDialog(
    jobId: String,
    error: String?,
    isVerifying: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        title = { Text("Confirm delivery") },
        text = {
            Column {
                Text(
                    text = "Enter the delivery code sent to the buyer. After it is verified, you can upload delivery evidence.",
                    color = KilivanaTextMuted,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) code = it },
                    label = { Text("Delivery code") },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = error, color = KilivanaNotificationRed, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(code) }, enabled = !isVerifying) {
                Text(
                    if (isVerifying) "Verifying..." else "Confirm",
                    color = KilivanaGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isVerifying) {
                Text("Cancel", color = KilivanaTextMuted)
            }
        }
    )
}

@Composable
private fun DeliveryProofDialog(
    isSubmitting: Boolean,
    error: String?,
    photoUri: Uri?,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSubmit: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var recipientName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delivery evidence") },
        text = {
            Column {
                Text(
                    text = "The delivery code was verified. A photo is optional; add the recipient name or attach photo/signature evidence.",
                    color = KilivanaTextMuted,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = recipientName,
                    onValueChange = { recipientName = it },
                    label = { Text("Recipient name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onTakePhoto) { Text("Take photo") }
                    TextButton(onClick = onPickPhoto) { Text("Choose photo") }
                }
                if (photoUri != null) {
                    AsyncImage(
                        model = photoUri,
                        contentDescription = "Selected delivery evidence photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    TextButton(onClick = onRemovePhoto, enabled = !isSubmitting) {
                        Text("Remove photo", color = KilivanaTextMuted)
                    }
                }
                if (error != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = error, color = KilivanaNotificationRed, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(recipientName, "") },
                enabled = !isSubmitting
            ) {
                Text(
                    text = if (isSubmitting) "Uploading & submitting..." else "Submit proof",
                    color = KilivanaGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel", color = KilivanaTextMuted)
            }
        }
    )
}

@Composable
private fun TripStep(
    label: String,
    done: Boolean,
    current: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    when {
                        done -> KilivanaGreen
                        current -> KilivanaGreenCard
                        else -> KilivanaTextMuted.copy(alpha = 0.25f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = KilivanaWhite,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = if (done || current) KilivanaTextPrimary else KilivanaTextMuted,
            fontSize = 12.sp,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/** Previews the trip route screen with a sample job and inactive navigation callbacks. */
@Preview(showSystemUi = true)
@Composable
private fun JobRouteScreenPreview() {
    KilivanaTheme {
        JobRouteScreen(job = sampleJobs().first(), onBack = {}, onDeliveryComplete = {})
    }
}