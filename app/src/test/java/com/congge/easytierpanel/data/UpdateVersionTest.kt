package com.congge.easytierpanel.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {
    @Test fun newer_majorMinorPatch() {
        assertTrue(UpdateVersion.newer("2.10.0", "2.9.9"))
        assertTrue(UpdateVersion.newer("v2.4.1", "2.4.0"))
        assertTrue(UpdateVersion.newer("2.4", "2.3.9"))
        assertFalse(UpdateVersion.newer("2.4.0", "2.4.0"))
        assertFalse(UpdateVersion.newer("2.3.9", "2.4.0"))
    }

    @Test fun newer_handlesPrefixAndSuffix() {
        assertEquals("2.4.0", UpdateVersion.normalize("V2.4.0-rc1"))
        assertTrue(UpdateVersion.newer("2.4.0-rc1", "2.3.0"))
        assertFalse(UpdateVersion.newer("2.4.0-beta.2", "2.4.0"))
        assertFalse(UpdateVersion.newer("garbage", "2.4.0"))
    }

    @Test fun newer_largerNumbersAreNumericNotLexical() {
        assertTrue(UpdateVersion.newer("2.4.10", "2.4.9"))
        assertFalse(UpdateVersion.newer("2.4.9", "2.4.10"))
    }
}
