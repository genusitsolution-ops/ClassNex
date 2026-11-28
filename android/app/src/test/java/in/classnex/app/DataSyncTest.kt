package `in`.classnex.app

import `in`.classnex.app.data.DataSync
import `in`.classnex.app.data.Freshness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "data changed" signal that keeps every screen in step. */
class DataSyncTest {
    @Test fun successfulWritesBumpTheVersion() {
        val v = DataSync.version.value
        DataSync.onResponse("POST", "students", true)
        DataSync.onResponse("PUT", "branches/3", true)
        DataSync.onResponse("DELETE", "students/4/parents/9", true)
        assertEquals(v + 3, DataSync.version.value)
    }

    @Test fun readsFailuresAndNonDataCallsDoNot() {
        val v = DataSync.version.value
        DataSync.onResponse("GET", "students", true)
        DataSync.onResponse("POST", "students", false)
        DataSync.onResponse("POST", "auth/login", true)
        DataSync.onResponse("POST", "notifications/read", true)
        DataSync.onResponse("POST", "ocr/parse", true)
        DataSync.onResponse("POST", "payments/12/share", true)
        DataSync.onResponse("POST", "devices", true)
        assertEquals(v, DataSync.version.value)
    }

    @Test fun accountPaths() {
        assertTrue(DataSync.affectsAccount("academy"))
        assertTrue(DataSync.affectsAccount("notification-settings"))
        assertFalse(DataSync.affectsAccount("students/4"))
    }

    @Test fun freshnessFollowsTheVersion() {
        val f = Freshness(maxAgeMs = 60_000)
        assertFalse("nothing loaded yet: nothing to refresh", f.isStale(DataSync.version.value + 5))
        f.mark()
        assertFalse(f.isStale(DataSync.version.value))
        DataSync.changed()
        assertTrue(f.isStale(DataSync.version.value))
        f.mark()
        assertFalse(f.isStale(DataSync.version.value))
    }

    @Test fun freshnessExpiresWithAge() {
        val f = Freshness(maxAgeMs = 0)
        f.mark()
        Thread.sleep(5)
        assertTrue(f.isStale(DataSync.version.value))
    }
}
