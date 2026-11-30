package uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.service.events

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.common.toOffsetDateTime
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.entity.BookingType
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.entity.VideoBooking
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.isCloseTo
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.isEqualTo
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.repository.VideoBookingRepository
import java.time.LocalDateTime
import java.util.Optional

class OutboundEventsServiceTest {

  private val eventsPublisher: OutboundEventsPublisher = mock()
  private val repository: VideoBookingRepository = mock()
  private val service = OutboundEventsService(eventsPublisher, repository)
  private val eventCaptor = argumentCaptor<DomainEvent<*>>()

  @BeforeEach
  fun before() {
    val mockBooking = mock<VideoBooking>()
    whenever { mockBooking.bookingType } doReturn BookingType.COURT
    whenever { repository.findById(anyLong()) } doReturn Optional.of(mockBooking)
  }

  @Test
  fun `should publish video booking created outbound event`() {
    service.send(DomainEventType.VIDEO_BOOKING_CREATED, 1)

    verify(
      expectedEventType = DomainEventType.VIDEO_BOOKING_CREATED,
      expectedAdditionalInformation = VideoBookingInformation(1, "COURT"),
      expectedDescription = "A new video booking has been created in the book a video link service",
    )
  }

  @Test
  fun `should publish appointment created outbound event`() {
    service.send(DomainEventType.APPOINTMENT_CREATED, 1)

    verify(
      expectedEventType = DomainEventType.APPOINTMENT_CREATED,
      expectedAdditionalInformation = AppointmentInformation(1),
      expectedDescription = "A new prison appointment has been created in the book a video link service",
    )
  }

  @Test
  fun `should publish video booking cancelled outbound event`() {
    service.send(DomainEventType.VIDEO_BOOKING_CANCELLED, 1)

    verify(
      expectedEventType = DomainEventType.VIDEO_BOOKING_CANCELLED,
      expectedAdditionalInformation = VideoBookingInformation(1, "COURT"),
      expectedDescription = "A video booking has been cancelled in the book a video link service",
    )
  }

  @Test
  fun `should not be able to publish prisoner released event`() {
    val error = assertThrows<IllegalArgumentException> {
      service.send(DomainEventType.PRISONER_RELEASED, 1)
    }

    error.message isEqualTo "Unsupported domain event ${DomainEventType.PRISONER_RELEASED}"

    verifyNoInteractions(eventsPublisher)
  }

  private fun verify(
    expectedEventType: DomainEventType,
    expectedAdditionalInformation: AdditionalInformation,
    expectedOccurredAt: LocalDateTime = LocalDateTime.now(),
    expectedDescription: String,
  ) {
    verify(eventsPublisher).send(eventCaptor.capture())

    with(eventCaptor.firstValue) {
      eventType isEqualTo expectedEventType.eventType
      additionalInformation isEqualTo expectedAdditionalInformation
      occurredAt.toOffsetDateTime().toLocalDateTime() isCloseTo expectedOccurredAt
      description isEqualTo expectedDescription
    }

    verifyNoMoreInteractions(eventsPublisher)
  }
}
