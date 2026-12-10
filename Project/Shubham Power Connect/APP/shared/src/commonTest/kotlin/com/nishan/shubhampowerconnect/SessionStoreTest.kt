package com.nishan.shubhampowerconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SessionStoreTest {

    private class FakeSessionStorage(var value: String? = null) : SessionStorage {
        var writes = 0
        var cleared = false

        override fun read(): String? = value

        override fun write(value: String) {
            this.value = value
            writes++
        }

        override fun clear() {
            value = null
            cleared = true
        }
    }

    private val day = 24L * 60L * 60L * 1000L
    private val start = 1_700_000_000_000L

    @Test
    fun savedSessionLoadsWithinThirtyDays() {
        val storage = FakeSessionStorage()
        SessionStore.save(storage, "user_9800000000", "9800000000", Roles.ADMIN, nowMillis = start)

        val loaded = SessionStore.load(storage, nowMillis = start + 29 * day)

        assertNotNull(loaded)
        assertEquals("user_9800000000", loaded.uid)
        assertEquals("9800000000", loaded.phoneNumber)
        assertEquals(Roles.ADMIN, loaded.role)
    }

    @Test
    fun loadingRenewsTheWindow() {
        val storage = FakeSessionStorage()
        SessionStore.save(storage, "user_1", "9800000001", Roles.CUSTOMER, nowMillis = start)

        assertNotNull(SessionStore.load(storage, nowMillis = start + 29 * day))
        // 58 days after the original save, but only 29 days after the last launch.
        assertNotNull(SessionStore.load(storage, nowMillis = start + 58 * day))
    }

    @Test
    fun expiredSessionIsRejectedAndDeleted() {
        val storage = FakeSessionStorage()
        SessionStore.save(storage, "user_1", "9800000001", Roles.CUSTOMER, nowMillis = start)

        assertNull(SessionStore.load(storage, nowMillis = start + 30 * day))
        assertEquals(true, storage.cleared)
        assertNull(storage.value)
    }

    @Test
    fun corruptOrForeignFileIsRejected() {
        val storage = FakeSessionStorage("not a session")

        assertNull(SessionStore.load(storage, nowMillis = start))
        assertEquals(true, storage.cleared)
    }

    @Test
    fun blankUidIsNotSaved() {
        val storage = FakeSessionStorage()

        SessionStore.save(storage, "", "9800000001", Roles.CUSTOMER, nowMillis = start)

        assertNull(storage.value)
    }

    @Test
    fun clockRollbackDoesNotExtendTheSession() {
        val storage = FakeSessionStorage()
        SessionStore.save(storage, "user_1", "9800000001", Roles.CUSTOMER, nowMillis = start)

        assertNull(SessionStore.load(storage, nowMillis = start - day))
    }
}
