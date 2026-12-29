package com.wa.la.core.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewOnceModeAvailabilityTest {

    @Test
    fun buildsExposeViewOnceMode() {
        assertTrue(WaRealtimeService.isAndroidCompanionModeAvailable)
    }

    @Test
    fun switchIsShownWhenAvailableOrAlreadyOn() {
        assertFalse(WaRealtimeService.shouldShowViewOnceModeToggle(available = false, currentlyOn = false))
        // Someone already using it must still be able to switch back.
        assertTrue(WaRealtimeService.shouldShowViewOnceModeToggle(available = false, currentlyOn = true))
        assertTrue(WaRealtimeService.shouldShowViewOnceModeToggle(available = true, currentlyOn = false))
    }

    @Test
    fun availableBuildsCanTurnItOn() {
        assertFalse(WaRealtimeService.canTurnOnViewOnceMode(available = false))
        assertTrue(WaRealtimeService.canTurnOnViewOnceMode(available = true))
    }
}
