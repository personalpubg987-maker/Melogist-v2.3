package com.raza.melogist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PerformanceDefaultsTest {
    @Test
    fun freshInstallEnablesEveryPerformanceSwitch() {
        val fresh = PerformanceChoice.decode("", PerformancePolicy.defaults)

        assertEquals(PerformanceChoice.defaults, fresh)
        assertTrue(fresh.all(PerformancePolicy.eligible(hasThermal = true)))
        assertTrue(fresh.all(PerformancePolicy.eligible(hasThermal = false)))
        assertEquals(Extra.all, fresh.more)
        assertEquals(63, PerformancePolicy.recommended.countOneBits())
        assertEquals(22, Extra.defaults.countOneBits())
    }

    @Test
    fun savedChoicesAreNotOverwrittenByDefaults() {
        val cleared = PerformanceChoice(0L, 0)
        assertEquals(cleared, PerformanceChoice.decode(cleared.encode(), PerformancePolicy.defaults))

        val customized =
            PerformanceChoice.defaults
                .withMain(PerformancePolicy.lyrics.toLong(), enabled = false)
                .withExtra(Extra.fast, enabled = false)
        assertEquals(customized, PerformanceChoice.decode(customized.encode(), PerformancePolicy.defaults))
    }

    @Test
    fun legacyLowBitsSurviveMigrationWhileNewHighBitsAreEnabled() {
        val legacy = PerformancePolicy.colors or PerformancePolicy.preload
        val migrated = PerformanceChoice.decode("", legacy)

        assertEquals(legacy.toLong() or PerformancePolicy.extraDefaults, migrated.main)
        assertEquals(Extra.all, migrated.more)
    }
}
