package com.batya.oncampus.viewmodel

import android.app.Application
import android.location.Location
import app.cash.turbine.test
import com.batya.oncampus.data.model.AccessibilitySettings
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.data.repository.LocationRepository
import com.batya.oncampus.data.repository.PreferenceRepository
import com.batya.oncampus.data.repository.SignalRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations

@OptIn(ExperimentalCoroutinesApi::class)
class SignalViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Mock private lateinit var application: Application
    @Mock private lateinit var repository: SignalRepository
    @Mock private lateinit var locationRepository: LocationRepository
    @Mock private lateinit var preferenceRepository: PreferenceRepository
    @Mock private lateinit var auth: FirebaseAuth
    @Mock private lateinit var firebaseUser: FirebaseUser

    private lateinit var viewModel: SignalViewModel

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        Dispatchers.setMain(testDispatcher)

        // Application returns its own context (used by the VM).
        `when`(application.applicationContext).thenReturn(application)

        // Auth: pretend a user is already signed in so signInAnonymously doesn't run.
        `when`(auth.currentUser).thenReturn(firebaseUser)
        `when`(firebaseUser.uid).thenReturn("test-uid")

        // Default preference flows.
        `when`(preferenceRepository.radiusFlow).thenReturn(flowOf(null))
        `when`(preferenceRepository.accessibilitySettingsFlow)
            .thenReturn(flowOf(AccessibilitySettings()))
        `when`(preferenceRepository.campusIdFlow).thenReturn(flowOf("test-campus"))

        // Default repository flow (empty feed).
        `when`(repository.getSignalsForCampus("test-campus")).thenReturn(flowOf(emptyList()))
        `when`(repository.observeRemoteSignalsForCampus("test-campus"))
            .thenReturn(flowOf(emptyList()))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `filteredSignals filters out far signals when location is known`() = runTest {
        val userLoc = org.mockito.Mockito.mock(Location::class.java)
        `when`(userLoc.latitude).thenReturn(0.0)
        `when`(userLoc.longitude).thenReturn(0.0)

        val nearSignal = Signal(
            id = "1",
            text = "Near",
            campusId = "test-campus",
            latitude = 0.001, // ~157 meters away
            longitude = 0.001,
            expiryTimestamp = System.currentTimeMillis() + 100_000
        )
        val farSignal = Signal(
            id = "2",
            text = "Far",
            campusId = "test-campus",
            latitude = 1.0,
            longitude = 1.0,
            expiryTimestamp = System.currentTimeMillis() + 100_000
        )

        `when`(repository.getSignalsForCampus("test-campus"))
            .thenReturn(flowOf(listOf(nearSignal, farSignal)))
        `when`(locationRepository.getCurrentLocation()).thenReturn(userLoc)

        viewModel = SignalViewModel(
            application, repository, locationRepository, preferenceRepository, auth
        )
        advanceUntilIdle()

        viewModel.filteredSignals.test {
            // First emission is the empty initial value from stateIn.
            assertEquals(emptyList<Signal>(), awaitItem())
            val result = awaitItem()
            assertEquals(1, result.size)
            assertEquals("Near", result[0].text)
        }
    }

    @Test
    fun `filteredSignals excludes expired signals`() = runTest {
        val now = System.currentTimeMillis()
        val active = Signal(
            id = "1",
            text = "Active",
            campusId = "test-campus",
            expiryTimestamp = now + 60_000,
            latitude = 0.0,
            longitude = 0.0
        )
        val expired = Signal(
            id = "2",
            text = "Expired",
            campusId = "test-campus",
            expiryTimestamp = now - 60_000,
            latitude = 0.0,
            longitude = 0.0
        )

        `when`(repository.getSignalsForCampus("test-campus"))
            .thenReturn(flowOf(listOf(active, expired)))
        `when`(locationRepository.getCurrentLocation()).thenReturn(null)

        viewModel = SignalViewModel(
            application, repository, locationRepository, preferenceRepository, auth
        )
        advanceUntilIdle()

        viewModel.filteredSignals.test {
            assertEquals(emptyList<Signal>(), awaitItem())
            val result = awaitItem()
            assertTrue(result.any { it.text == "Active" })
            assertTrue(result.none { it.text == "Expired" })
        }
    }
}
