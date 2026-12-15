package com.congge.easytierpanel

import com.congge.easytierpanel.ui.AppLogEntry
import com.congge.easytierpanel.ui.appErrorItemKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class EventLogKeyTest {
    @Test
    fun identicalErrorsInSameSecondReceiveDistinctKeys() {
        // Reproduces the report key 11:20:17-659418050 twice: same timeLabel and same data-class hash.
        val a = AppLogEntry("11:20:17", "读取日志超时")
        val b = a.copy()
        assertEquals(a.hashCode(), b.hashCode())
        val keys = listOf(a, b).mapIndexed { index, _ -> appErrorItemKey(index) }
        assertEquals(listOf("app-error-0", "app-error-1"), keys)
        assertNotEquals(keys[0], keys[1])
    }
}
