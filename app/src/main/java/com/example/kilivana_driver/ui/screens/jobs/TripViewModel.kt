package com.example.kilivana_driver.ui.screens.jobs

import android.app.Application
import android.net.Uri
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kilivana_driver.data.model.Job
import com.example.kilivana_driver.data.model.ProofOfDelivery
import com.example.kilivana_driver.data.model.TrackingConfig
import com.example.kilivana_driver.data.model.TripStage
import com.example.kilivana_driver.data.network.JobsRepository
import com.example.kilivana_driver.data.network.LocationRepository
import com.example.kilivana_driver.data.network.SessionStore
import com.example.kilivana_driver.data.network.TripRepository
import com.example.kilivana_driver.ui.screens.map.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for the active trip (En Route screen).
 *
 * Coordinates:
 * - GPS location stream
 * - Route calculation
 * - Active-trip state via TripRepository
 * - Trip lifecycle
 * - Smooth vehicle animation
 *
 * The foreground LocationTrackingService is the sole GPS uploader.
 *
 * Driver flow:
 * - Accept job (POST /api/v1/trips/jobs/{jobId}/accept) -> returns TripStatus with tripId
 * - Start tracking (POST /api/v1/trips/{tripId}/tracking/start)
 * - Advance status (POST /api/v1/trips/{tripId}/status) with status like "PICKED_UP"
 * - Push location (POST /api/v1/trips/{tripId}/location)
 * - Verify buyer handover code (POST /api/v1/trips/{tripId}/otp/verify?otp=123456)
 * - File proof of delivery (POST /api/v1/trips/{tripId}/proof) - this COMPLETES the delivery
 * - Optional photo upload (POST /api/v1/trips/{tripId}/proof-photo)
 */
class TripViewModel(application: Application) : AndroidViewModel(application) {

    private val locationRepository = LocationRepository()
    private val tripRepository = TripRepository(locationRepository = locationRepository)
    private val jobsRepository = JobsRepository()
    private val trackingConfig = TrackingConfig.DEFAULT

    // ---- Inputs from the screen ----

    private var _job: Job? = null
    val job: Job? get() = _job

    var currentLocation: Location? = null
        private set

    private var _targetGeoPoint: GeoPoint? = null
    val targetGeoPoint: GeoPoint? get() = _targetGeoPoint

    // ---- Derived state ----

    val tripStage: StateFlow<TripStage?> = tripRepository.tripStage

    val isBusy: StateFlow<Boolean> = tripRepository.isBusy

    val lastError: StateFlow<String?> = tripRepository.lastError

    private val _isSubmittingProof = MutableStateFlow(false)
    val isSubmittingProof: StateFlow<Boolean> =
        _isSubmittingProof.asStateFlow()

    private val _isVerifyingOtp = MutableStateFlow(false)
    val isVerifyingOtp: StateFlow<Boolean> =
        _isVerifyingOtp.asStateFlow()

    private val _otpError = MutableStateFlow<String?>(null)
    val otpError: StateFlow<String?> = _otpError.asStateFlow()

    private val _otpVerified = MutableStateFlow(false)
    val otpVerified: StateFlow<Boolean> = _otpVerified.asStateFlow()

    private var otpVerifiedJobId: String? = null
    private var otpCode: String? = null

    private val _proofError = MutableStateFlow<String?>(null)
    val proofError: StateFlow<String?> = _proofError.asStateFlow()

    private val _proofFiled = MutableStateFlow(false)
    val proofFiled: StateFlow<Boolean> = _proofFiled.asStateFlow()

    val activeTripId: StateFlow<String?> = tripRepository.activeTripId
    val trackingActive: StateFlow<Boolean> = tripRepository.trackingActive

    private val _backendStatusString = MutableStateFlow<String?>(null)
    val backendStatusString: StateFlow<String?> =
        _backendStatusString.asStateFlow()


    private val _routePoints = MutableStateFlow<List<GeoPoint>?>(null)
    val routePoints: StateFlow<List<GeoPoint>?> =
        _routePoints.asStateFlow()

    var _usingEstimatedRoute = MutableStateFlow(false)
    val usingEstimatedRoute: StateFlow<Boolean> =
        _usingEstimatedRoute.asStateFlow()

    private val _distanceLabel = MutableStateFlow("")
    val distanceLabel: StateFlow<String> =
        _distanceLabel.asStateFlow()

    // ---- Heading and animation state ----

    private var lastLocationForHeading: GeoPoint? = null
    private var _currentHeading = 0f
    private var hasInitialHeading = false
    private var lastRouteFetchAtMs = 0L

    // ---- Initialization ----

    fun initialize(job: Job) {
        _job = job

        _isSubmittingProof.value = false
        _isVerifyingOtp.value = false
        _otpError.value = null

        _otpVerified.value = otpVerifiedJobId == job.id

        if (!_otpVerified.value) {
            otpVerifiedJobId = null
        }

        _proofError.value = null
        _proofFiled.value = false

        val isInTransit =
            TripRepository.tripStageForStatus(job.backendStatus.orEmpty()) ==
                TripStage.IN_TRANSIT
        val isPickedUp =
            job.backendStatus?.trim()?.lowercase() == "picked_up"

        _targetGeoPoint = if (isInTransit || isPickedUp) {
            GeoPoint(job.dropoffLat, job.dropoffLon)
        } else {
            GeoPoint(job.pickupLat, job.pickupLon)
        }

        _routePoints.value = null
        _usingEstimatedRoute.value = false

        _distanceLabel.value =
            if (isInTransit) {
                "Finding route to buyer…"
            } else {
                "Finding route to farmer…"
            }

        lastRouteFetchAtMs = 0L

        tripRepository.restoreSavedStatus(
            job.backendStatus,
            job.tripId
        )

        _backendStatusString.value = job.backendStatus

        viewModelScope.launch {
            tripRepository.backendStatus.collect { status ->
                _backendStatusString.value = status?.status
            }
        }
    }

    // ---- Location updates ----

    fun onLocationUpdate(location: Location) {
        currentLocation = location

        val geoPoint = GeoPoint(
            location.latitude,
            location.longitude
        )

        updateHeading(location)
        maybeRecalculateRoute(geoPoint)
    }

    // ---- Start trip ----

    fun startTrip() {
        val job = _job ?: return

        // If we already have a trip for this job, just restore state — don't re-accept.
        val existingTripId = job.tripId?.takeIf { it.isNotBlank() }
            ?: tripRepository.activeTripId.value

        if (existingTripId != null) {
            tripRepository.restoreSavedStatus(job.backendStatus, job.tripId)
            _backendStatusString.value = job.backendStatus
            fetchRouteToTarget()
            return
        }

        // ViewModel was recreated (app closed/reopened): try to recover the active trip from the backend.
        _proofError.value = null
        viewModelScope.launch {
            val recoveredTripId = tripRepository.resolveTripIdForJob(job.id)

            if (recoveredTripId != null) {
                tripRepository.restoreSavedStatus(job.backendStatus, recoveredTripId)
                _backendStatusString.value = job.backendStatus
                fetchRouteToTarget()
                return@launch
            }

            // No existing trip — accept the job fresh.
            val numericJobId = job.id.toLongOrNull() ?: return@launch

            val result = tripRepository.acceptJob(numericJobId)

            result.fold(
                onSuccess = { tripStatus ->
                    tripRepository.restoreSavedStatus(
                        tripStatus.status,
                        tripStatus.tripId
                    )
                },
                onFailure = { error ->
                    _proofError.value =
                        error.message ?: "Could not accept job."
                }
            )

            fetchRouteToTarget()
        }
    }

    // ---- Mark as picked up ----

    fun advanceToEnRouteToPickup() {
        val job = _job ?: return
        _proofError.value = null

        viewModelScope.launch {
            val tripId = resolveTripId(job) ?: return@launch
            val result = tripRepository.advanceToEnRouteToPickup(tripId)
            if (result.isFailure) {
                _proofError.value = result.exceptionOrNull()?.message ?: "Could not advance to en route to pickup."
                return@launch
            }
            fetchRouteToTarget()
        }
    }

    fun advanceToArrivedAtPickup() {
        val job = _job ?: return
        _proofError.value = null

        viewModelScope.launch {
            val tripId = resolveTripId(job) ?: return@launch
            val result = tripRepository.advanceToArrivedAtPickup(tripId)
            if (result.isFailure) {
                _proofError.value = result.exceptionOrNull()?.message ?: "Could not mark arrived at pickup."
                return@launch
            }
            fetchRouteToTarget()
        }
    }

    fun advanceToPickedUpStep() {
        val job = _job ?: return

        _proofError.value = null

        viewModelScope.launch {
            val tripId = resolveTripId(job)

            if (tripId == null) {
                _proofError.value =
                    tripRepository.lastError.value
                        ?: "Could not find a trip for this job. Refresh jobs or contact dispatch."

                return@launch
            }

            val result = tripRepository.advanceToPickedUp(tripId)

            if (result.isFailure) {
                _proofError.value =
                    result.exceptionOrNull()?.message
                        ?: "Could not confirm pickup."

                return@launch
            }

            _targetGeoPoint = GeoPoint(
                job.dropoffLat,
                job.dropoffLon
            )

            _routePoints.value = null
            _usingEstimatedRoute.value = false
            _distanceLabel.value = "Finding route to buyer…"

            lastRouteFetchAtMs = 0L

            fetchRouteToTarget()
        }
    }

    /** Starts transit to buyer after pickup is confirmed. POSTs IN_TRANSIT. */
    fun advanceToInTransitStep() {
        val job = _job ?: return

        _proofError.value = null

        viewModelScope.launch {
            val tripId = resolveTripId(job)

            if (tripId == null) {
                _proofError.value =
                    tripRepository.lastError.value
                        ?: "Could not find a trip for this job. Refresh jobs or contact dispatch."

                return@launch
            }

            val result = tripRepository.advanceToInTransit(tripId)

            if (result.isFailure) {
                _proofError.value =
                    result.exceptionOrNull()?.message
                        ?: "Could not start transit."

                return@launch
            }

            _routePoints.value = null
            _usingEstimatedRoute.value = false
            _distanceLabel.value = "Finding route to buyer…"

            lastRouteFetchAtMs = 0L

            fetchRouteToTarget()
        }
    }

    /** Legacy combined convenience: advances all three pickup steps in sequence. */
    fun markPickedUp() {
        val job = _job ?: return

        _proofError.value = null

        viewModelScope.launch {
            val tripId = resolveTripId(job)

            if (tripId == null) {
                _proofError.value =
                    tripRepository.lastError.value
                        ?: "Could not find a trip for this job. Refresh jobs or contact dispatch."

                return@launch
            }

            val result = tripRepository.advancePickupSteps(tripId)

            if (result.isFailure) {
                _proofError.value =
                    result.exceptionOrNull()?.message
                        ?: "Could not confirm pickup."

                return@launch
            }

            _targetGeoPoint = GeoPoint(
                job.dropoffLat,
                job.dropoffLon
            )

            _routePoints.value = null
            _usingEstimatedRoute.value = false
            _distanceLabel.value = "Finding route to buyer…"

            lastRouteFetchAtMs = 0L

            fetchRouteToTarget()
        }
    }

    // ---- OTP verification ----

    fun verifyDeliveryOtp(otp: String) {
        if (_isVerifyingOtp.value || _otpVerified.value) return

        if (otp.isBlank()) {
            _otpError.value = "Enter the buyer's delivery code."
            return
        }

        val job = _job ?: return

        viewModelScope.launch {
            _isVerifyingOtp.value = true
            _otpError.value = null

            val jobId = job.id.toLongOrNull()

            if (jobId == null) {
                _otpError.value = "Could not find job ID."
                _isVerifyingOtp.value = false
                return@launch
            }

            val result = tripRepository.verifyOtp(jobId, otp.trim())

            _isVerifyingOtp.value = false

            result.fold(
                onSuccess = { updated ->
                    tripRepository.restoreSavedStatus(
                        updated.status,
                        updated.tripId
                    )

                    otpVerifiedJobId = job.id
                    otpCode = otp.trim()
                    _otpVerified.value = true
                },
                onFailure = { error ->
                    _otpError.value =
                        error.message ?: "Could not verify the delivery code."
                }
            )
        }
    }

    // ---- Proof of delivery ----

    fun fileDeliveryProof(
        recipientName: String,
        photoUri: Uri?,
        signatureUrl: String
    ) {
        if (_isSubmittingProof.value) return

        val job = _job ?: return
        val jobId = job.id.toLongOrNull()?.takeIf { it > 0L }

        if (jobId == null) {
            _proofError.value = "This job has an invalid ID."
            return
        }

        if (!_otpVerified.value) {
            _proofError.value =
                "Verify the buyer's delivery code before submitting evidence."

            return
        }

        if (
            recipientName.isBlank() &&
            photoUri == null &&
            signatureUrl.isBlank()
        ) {
            _proofError.value =
                "Add recipient name, photo, or signature as delivery evidence."

            return
        }

        viewModelScope.launch {
            _isSubmittingProof.value = true
            _proofError.value = null

            val photoUrl = if (photoUri != null) {
                val tripId = resolveTripId(job)

                if (tripId == null) {
                    _proofError.value =
                        tripRepository.lastError.value
                            ?: "Could not find the active delivery."

                    _isSubmittingProof.value = false
                    return@launch
                }

                val upload = tripRepository.uploadProofPhoto(
                    tripId = tripId,
                    contentResolver = getApplication<Application>()
                        .contentResolver,
                    uri = photoUri,
                    cacheDir = getApplication<Application>().cacheDir
                )

                upload.getOrElse { error ->
                    _proofError.value =
                        error.message
                            ?: "Could not upload the delivery photo. Please retry."

                    _isSubmittingProof.value = false
                    return@launch
                }
            } else {
                null
            }

            val tripId = resolveTripId(job)

            if (tripId == null) {
                _proofError.value = "Could not find trip ID"
                _isSubmittingProof.value = false
                return@launch
            }

            val proof = ProofOfDelivery(
                logisticsJobId = jobId,
                recipientName = recipientName.trim()
                    .takeIf { it.isNotEmpty() },
                photoUrl = photoUrl,
                signatureUrl = signatureUrl.trim()
                    .takeIf { it.isNotEmpty() },
                deliveredAt = java.time.Instant.now().toString(),
                deliveryStatus = "DELIVERED"
            )

            val result = tripRepository.fileProof(
                jobId,
                tripId,
                proof,
                otp = otpCode
            )

            _isSubmittingProof.value = false

            result.fold(
                onSuccess = {
                    tripRepository.stopTracking("COMPLETED")
                    _proofFiled.value = true
                    otpCode = null
                },
                onFailure = { error ->
                    _proofError.value =
                        error.message ?: "Could not submit delivery proof."
                }
            )
        }
    }

    // ---- Cancel trip ----

    fun cancelTrip() {
        viewModelScope.launch {
            val job = _job ?: return@launch
            val id = job.id.toLongOrNull() ?: return@launch

            val cancelled = jobsRepository.cancelJob(
                id,
                "Driver cancelled the delivery"
            )

            if (cancelled.isSuccess) {
                tripRepository.stopTracking("CANCELLED")
            } else {
                _proofError.value =
                    cancelled.exceptionOrNull()?.message
                        ?: "Could not cancel delivery."
            }
        }
    }

    // ---- Backend synchronization ----

    fun syncFromBackend() {
        viewModelScope.launch {
            tripRepository.syncStatus()
        }
    }

    fun checkForActiveTrip() {
        viewModelScope.launch {
            tripRepository.checkForActiveTrip()
        }
    }

    // ---- Map helpers ----

    fun getCurrentVehiclePosition(): GeoPoint? =
        currentLocation?.let {
            GeoPoint(it.latitude, it.longitude)
        }

    fun getCurrentHeading(): Float = _currentHeading

    fun setCurrentHeading(heading: Float) {
        _currentHeading = heading
    }

    fun getPickupPoint(): GeoPoint? =
        _job?.let {
            GeoPoint(it.pickupLat, it.pickupLon)
        }

    fun getDropoffPoint(): GeoPoint? =
        _job?.let {
            GeoPoint(it.dropoffLat, it.dropoffLon)
        }

    // ---- Private helpers ----

    private fun updateHeading(location: Location) {
        val now = GeoPoint(
            location.latitude,
            location.longitude
        )

        val previous = lastLocationForHeading

        when {
            location.hasBearing() &&
                location.speed >= trackingConfig.minSpeedForBearing -> {

            _currentHeading = location.bearing
            lastLocationForHeading = now
            hasInitialHeading = true
        }

            previous != null &&
                previous.distanceToAsDouble(now) >= MIN_MOVE_METERS_FOR_HEADING -> {

            _currentHeading = previous.bearingTo(now).toFloat()
            lastLocationForHeading = now
            hasInitialHeading = true
        }

            !hasInitialHeading && _targetGeoPoint != null -> {
            _currentHeading =
                now.bearingTo(_targetGeoPoint!!).toFloat()

            lastLocationForHeading = now
            hasInitialHeading = true
        }
        }
    }

    private fun maybeRecalculateRoute(current: GeoPoint) {
        val route = _routePoints.value
        val now = System.currentTimeMillis()

        val shouldRecalculate = when {
            route == null -> true
            else -> {
                val routeStart = route.firstOrNull()

                routeStart == null ||
                    current.distanceToAsDouble(routeStart) >
                    REROUTE_DISTANCE_METERS
            }
        }

        if (
            shouldRecalculate &&
            (
                route == null ||
                    now - lastRouteFetchAtMs >= REROUTE_MIN_INTERVAL_MS
            )
        ) {
            fetchRouteToTarget()
        }
    }

    private fun fetchRouteToTarget() {
        val target = _targetGeoPoint ?: return

        val current = currentLocation?.let {
            GeoPoint(it.latitude, it.longitude)
        } ?: return

        viewModelScope.launch(Dispatchers.IO) {
            lastRouteFetchAtMs = System.currentTimeMillis()

            val result =
                com.example.kilivana_driver.data.routing.RouteRepository
                    .fetchRoute(current, target)

            _routePoints.value = result.points
            _usingEstimatedRoute.value = !result.isRealRoute

            _distanceLabel.value = "%.1f km".format(
                com.example.kilivana_driver.data.routing.RouteRepository
                    .routeLengthKm(result.points)
            )
        }
    }

    private suspend fun resolveTripId(job: Job): String? =
        job.tripId?.takeIf { it.isNotBlank() }
            ?: tripRepository.resolveTripIdForJob(job.id)
            ?: tripRepository.activeTripId.value
                ?.takeIf { it.isNotBlank() }

    override fun onCleared() {
        super.onCleared()

        // Don't stop tracking here.
        // The foreground service continues in the background.
    }

    companion object {
        const val REROUTE_DISTANCE_METERS = 300.0
        const val REROUTE_MIN_INTERVAL_MS = 15_000L
        const val MIN_MOVE_METERS_FOR_HEADING = 10.0
    }
}