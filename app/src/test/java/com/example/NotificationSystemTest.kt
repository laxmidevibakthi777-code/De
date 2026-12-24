package com.example

import com.example.data.model.BookingStatus
import com.example.data.model.RideBookingDoc
import com.example.data.model.UserBookingDoc
import com.example.data.repository.DriverKycApplicationDoc
import com.example.util.NotificationDiffTracker
import com.example.util.RideNotificationCategory
import com.example.util.RideNotificationCenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSystemTest {

  @Test
  fun driverBookings_skipsInitialBaseline_thenAlertsNewBookingAndCancellationOnce() {
    val tracker = NotificationDiffTracker()
    val existing =
      RideBookingDoc(
        bookingId = "b_old",
        rideId = "r1",
        passengerName = "Asha",
        seatsBooked = 1,
        status = BookingStatus.CONFIRMED.value,
      )

    // First snapshot establishes baseline silently
    assertTrue(tracker.onDriverBookingsSnapshot("r1", listOf(existing), isHindi = false).isEmpty())

    // New booking triggers NEW_BOOKING alert
    val newBooking =
      RideBookingDoc(
        bookingId = "b_new",
        rideId = "r1",
        passengerName = "Rahul",
        seatsBooked = 2,
        status = BookingStatus.CONFIRMED.value,
      )
    val newEvents = tracker.onDriverBookingsSnapshot("r1", listOf(existing, newBooking), isHindi = false)
    assertEquals(1, newEvents.size)
    assertEquals(RideNotificationCategory.NEW_BOOKING, newEvents.first().category)
    assertTrue(newEvents.first().body.contains("Rahul"))

    // Duplicate snapshot does not re-emit
    assertTrue(tracker.onDriverBookingsSnapshot("r1", listOf(existing, newBooking), isHindi = false).isEmpty())

    // Cancellation triggers URGENT_ALERT
    val cancelled = newBooking.copy(status = BookingStatus.CANCELLED.value)
    val cancelEvents = tracker.onDriverBookingsSnapshot("r1", listOf(existing, cancelled), isHindi = false)
    assertEquals(1, cancelEvents.size)
    assertEquals(RideNotificationCategory.URGENT_ALERT, cancelEvents.first().category)
  }

  @Test
  fun riderBookings_tracksAcceptedOnboardCompletedAndCancelledTransitions() {
    val tracker = NotificationDiffTracker()
    val initial =
      UserBookingDoc(
        bookingId = "ub1",
        rideId = "r1",
        driverName = "Suresh",
        fromName = "Madhubani",
        toName = "Darbhanga",
        boardingPin = "7412",
        totalFare = 80,
        status = BookingStatus.CONFIRMED.value,
      )

    assertTrue(tracker.onRiderBookingsSnapshot(listOf(initial), isHindi = false).isEmpty())

    val accepted = initial.copy(status = BookingStatus.ACCEPTED.value)
    val acceptedEvents = tracker.onRiderBookingsSnapshot(listOf(accepted), isHindi = false)
    assertEquals(1, acceptedEvents.size)
    assertEquals(RideNotificationCategory.BOOKING_ACCEPTED, acceptedEvents.first().category)
    assertTrue(acceptedEvents.first().body.contains("7412"))

    val onboard = accepted.copy(status = BookingStatus.ONBOARD.value)
    val onboardEvents = tracker.onRiderBookingsSnapshot(listOf(onboard), isHindi = false)
    assertEquals(1, onboardEvents.size)
    assertEquals(RideNotificationCategory.TRIP_UPDATE, onboardEvents.first().category)

    val completed = onboard.copy(status = BookingStatus.COMPLETED.value)
    val completedEvents = tracker.onRiderBookingsSnapshot(listOf(completed), isHindi = false)
    assertEquals(1, completedEvents.size)
    assertEquals(RideNotificationCategory.TRIP_UPDATE, completedEvents.first().category)
    assertTrue(completedEvents.first().body.contains("80"))

    // Duplicate completed emission is suppressed
    assertTrue(tracker.onRiderBookingsSnapshot(listOf(completed), isHindi = false).isEmpty())
  }

  @Test
  fun kycAndAdminSnapshots_alertOnlyOnStatusTransitionsAndNewPending() {
    val tracker = NotificationDiffTracker()
    val pendingApp =
      DriverKycApplicationDoc(
        verifiedPhoneNumber = "+919999900001",
        driverName = "Vikash",
        status = "pending",
      )

    // Baseline silence
    assertTrue(tracker.onMyKycSnapshot(pendingApp, isHindi = false).isEmpty())
    val approvedEvents = tracker.onMyKycSnapshot(pendingApp.copy(status = "approved"), isHindi = false)
    assertEquals(1, approvedEvents.size)
    assertEquals(RideNotificationCategory.TRIP_UPDATE, approvedEvents.first().category)

    val rejectedEvents =
      tracker.onMyKycSnapshot(
        pendingApp.copy(status = "rejected", rejectionReason = "Blurry plate photo"),
        isHindi = false,
      )
    assertEquals(1, rejectedEvents.size)
    assertEquals(RideNotificationCategory.URGENT_ALERT, rejectedEvents.first().category)
    assertEquals("Blurry plate photo", rejectedEvents.first().body)

    // Admin pending queue
    assertTrue(tracker.onAdminApplicationsSnapshot(listOf(pendingApp), isHindi = false).isEmpty())
    val secondPending =
      DriverKycApplicationDoc(
        verifiedPhoneNumber = "+919999900002",
        driverName = "Manoj",
        status = "pending",
      )
    val adminEvents =
      tracker.onAdminApplicationsSnapshot(listOf(pendingApp, secondPending), isHindi = false)
    assertEquals(1, adminEvents.size)
    assertEquals(RideNotificationCategory.URGENT_ALERT, adminEvents.first().category)
    assertTrue(adminEvents.first().body.contains("Manoj"))
  }

  @Test
  fun fcmTypeMapping_routesToDistinctChannels() {
    assertEquals(
      RideNotificationCategory.NEW_BOOKING,
      RideNotificationCenter.categoryFromFcmType("new_booking"),
    )
    assertEquals(
      RideNotificationCategory.BOOKING_ACCEPTED,
      RideNotificationCenter.categoryFromFcmType("booking_accepted"),
    )
    assertEquals(
      RideNotificationCategory.URGENT_ALERT,
      RideNotificationCenter.categoryFromFcmType("kyc_rejected"),
    )
    assertEquals(
      RideNotificationCategory.TRIP_UPDATE,
      RideNotificationCenter.categoryFromFcmType("trip_completed"),
    )
  }
}
