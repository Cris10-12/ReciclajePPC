package com.udistrital.reciclajeppc

import com.udistrital.reciclajeppc.domain.model.*
import com.udistrital.reciclajeppc.ui.screens.generator.QuantityInput
import org.junit.Assert.*
import org.junit.Test

class PickupTest {
    private val published = RecycleRequest("r", "owner", MaterialType.PAPER, 4.0, "Calle 1",
        "El Recreo", "10:00–12:00", "", RequestStatus.AVAILABLE)
    private val accepted = published.transition("first", RequestStatus.ACCEPTED)

    @Test fun onlyOneRecyclerCanAccept() {
        assertEquals("first", accepted.recyclerId)
        assertThrows(IllegalStateException::class.java) { accepted.transition("second", RequestStatus.ACCEPTED) }
        assertThrows(IllegalStateException::class.java) { published.transition("owner", RequestStatus.ACCEPTED) }
    }

    @Test fun onlyAssignedRecyclerCanAdvanceInOrder() {
        assertThrows(IllegalStateException::class.java) { accepted.transition("owner", RequestStatus.ON_THE_WAY) }
        assertThrows(IllegalStateException::class.java) { accepted.transition("first", RequestStatus.COMPLETED) }
        val moving = accepted.transition("first", RequestStatus.ON_THE_WAY)
        val done = moving.transition("first", RequestStatus.COMPLETED)
        assertFalse(done.status.isOpen)
        assertThrows(IllegalStateException::class.java) { done.transition("owner", RequestStatus.CANCELLED, "Lluvia") }
    }

    @Test fun eitherParticipantCanCancelWithReason() {
        for (who in listOf("owner", "first")) {
            val cancelled = accepted.transition(who, RequestStatus.CANCELLED, "  Cambio de horario  ")
            assertEquals("Cambio de horario", cancelled.cancellationReason)
            assertEquals("first", cancelled.recyclerId)
            assertThrows(IllegalStateException::class.java) { accepted.transition(who, RequestStatus.CANCELLED, " ") }
        }
        assertThrows(IllegalStateException::class.java) { accepted.transition("second", RequestStatus.CANCELLED, "Lluvia") }
    }

    @Test fun quantitiesSupportDecimalsAndValidateRanges() {
        val range = QuantityInput(QuantityMode.RANGE, "1,5", "2,5").parse(MaterialType.PLASTIC)
        assertEquals(2.0, range!!.estimatedKg, 0.0)
        assertNull(QuantityInput(QuantityMode.EXACT, "NaN").parse(MaterialType.METAL))
        assertNull(QuantityInput(QuantityMode.RANGE, "2", "1").parse(MaterialType.GLASS))
        assertNull(QuantityInput(QuantityMode.APPROXIMATE, "0").parse(MaterialType.PAPER))
        assertEquals(5.5, QuantityInput(QuantityMode.APPROXIMATE, "5,5").parse(MaterialType.PAPER)!!.minimum, 0.0)
    }

    @Test fun locationsUseKilometersAndRespectCoordinateBounds() {
        val origin = Coordinates(0.0, 0.0)
        assertEquals(0.0, origin.distanceKm(origin), 0.0)
        assertEquals(111.195, origin.distanceKm(Coordinates(0.0, 1.0)), 0.01)
        assertThrows(IllegalArgumentException::class.java) { Coordinates(4.0, -181.0) }
    }
}
