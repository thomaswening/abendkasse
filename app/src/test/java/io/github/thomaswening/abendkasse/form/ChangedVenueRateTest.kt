package io.github.thomaswening.abendkasse.form

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A form charged at the 50,00 EUR an hour of [HALLE_NORD], whose rate is 60,00 EUR by now. */
private val FORM_WITH_CHANGED_RATE =
    COMPLETE_FORM.afterVenuePicked(HALLE_NORD).copy(venue = VenueChoice.Known(HALLE_NORD.copy(hourlyRateCents = 6_000)))

/** Tests of a venue's rate that changed while a draft waited ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)). */
class ChangedVenueRateTest {

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `a rate changed since it was pre-filled is noticed`(){
        // Act
        val changedRate = FORM_WITH_CHANGED_RATE.changedVenueRateCents

        // Assert
        assertEquals(6_000L, changedRate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `the draft is still charged at its own rate`(){
        // Act
        val cents = FORM_WITH_CHANGED_RATE.fee.cents

        // Assert
        assertEquals(5_000L, cents)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `an unchanged rate is not noticed`(){
        // Act
        val changedRate = COMPLETE_FORM.afterVenuePicked(HALLE_NORD).changedVenueRateCents

        // Assert
        assertNull(changedRate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a rate the performer changed for this gig is no change of the venue`(){
        // Act
        val changedRate = COMPLETE_FORM.afterVenuePicked(HALLE_NORD).afterFeeTyped("55").changedVenueRateCents

        // Assert
        assertNull(changedRate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053), [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `a flat fee has no note on the rate`(){
        // Act
        val changedRate = FORM_WITH_CHANGED_RATE.afterFeeKindChosen(FeeKind.FLAT).changedVenueRateCents

        // Assert
        assertNull(changedRate)
    }

    /** [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `taking over the new rate charges it and drops the note`(){
        // Act
        val form = FORM_WITH_CHANGED_RATE.afterVenueRateTakenOver()

        // Assert
        assertEquals(6_000L, form.fee.cents)
        assertNull(form.changedVenueRateCents)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048), [REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053) */
    @Test
    fun `while the rate has changed the box to keep a rate is not offered`(){
        // Act
        val offersKeepingRate = FORM_WITH_CHANGED_RATE.offersKeepingRate

        // Assert
        assertFalse(offersKeepingRate)
    }

    /** [REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048) */
    @Test
    fun `after taking over the new rate another rate can be kept, unticked at first`(){
        // Arrange
        val form = FORM_WITH_CHANGED_RATE.afterKeepingRateChosen(true).afterVenueRateTakenOver()

        // Act
        val retyped = form.afterFeeTyped("65")

        // Assert
        assertTrue(retyped.offersKeepingRate)
        assertFalse(retyped.fee.isKeepingRate)
    }
}
