package com.noxvision.app.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CreditPacksTest {

    @Test
    fun mapsEveryPackToItsCredits() {
        assertEquals(50, BillingManager.creditsForProduct("credits_50"))
        assertEquals(120, BillingManager.creditsForProduct("credits_120"))
        assertEquals(250, BillingManager.creditsForProduct("credits_250"))
        assertEquals(700, BillingManager.creditsForProduct("credits_700"))
        assertEquals(1500, BillingManager.creditsForProduct("credits_1500"))
    }

    @Test
    fun unknownProductGrantsNothing() {
        assertNull(BillingManager.creditsForProduct("credits_999999"))
        assertNull(BillingManager.creditsForProduct(""))
    }
}
