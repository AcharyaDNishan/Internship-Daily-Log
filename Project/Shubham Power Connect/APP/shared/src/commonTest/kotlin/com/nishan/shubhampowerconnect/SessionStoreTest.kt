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
    private val hour = 60L * 60L * 1000L
    private val start = 1_700_000_000_000L

    private fun tokenSession(
        accessExpiresAt: Long = start + hour,
        refreshExpiresAt: Long = start + 30 * day,
    ) = SavedSession(
        uid = "user_9800000000",
        phoneNumber = "9800000000",
        role = Roles.ADMIN,
        savedAtMillis = start,
        accessToken = "access",
        refreshToken = "refresh",
        accessExpiresAtMillis = accessExpiresAt,
        refreshExpiresAtMillis = refreshExpiresAt,
    )

    @Test
    fun tokenSessionLoadsWithinRefreshWindow() {
        val storage = FakeSessionStorage()
        SessionStore.save(storage, tokenSession(), nowMillis = start)

        val loaded = SessionStore.load(storage, nowMillis = start + 29 * day)

        assertNotNull(loaded)
        assertEquals("user_9800000000", loaded.uid)
        assertEquals("9800000000", loaded.phoneNumber)
        assertEquals(Roles.ADMIN, loaded.role)
        assertEquals("access", loaded.accessToken)
        assertEquals("refresh", loaded.refreshToken)
    }

    @Test
    fun expiredAccessTokenStillLoadsForRefresh() {
        val storage = FakeSessionStorage()
        SessionStore.save(
            storage,
            tokenSession(accessExpiresAt = start + hour),
            nowMillis = start,
        )

        // The access token is long gone; the refresh token is what keeps the
        // session loadable so `resumeSession` can mint a new access token.
        val loaded = SessionStore.load(storage, nowMillis = start + 10 * day)

        assertNotNull(loaded)
        assertEquals(start + hour, loaded.accessExpiresAtMillis)
    }

    @Test
    fun expiredRefreshTokenIsRejectedAndDeleted() {
        val storage = FakeSessionStorage()
        SessionStore.save(storage, tokenSession(), nowMillis = start)

        assertNull(SessionStore.load(storage, nowMillis = start + 30 * day))
        assertEquals(true, storage.cleared)
        assertNull(storage.value)
    }

    @Test
    fun tokenlessSessionKeepsThirtyDaySlidingWindow() {
        val storage = FakeSessionStorage()
        SessionStore.save(
            storage,
            SavedSession("user_1", "9800000001", Roles.CUSTOMER, savedAtMillis = start),
            nowMillis = start,
        )

        assertNotNull(SessionStore.load(storage, nowMillis = start + 29 * day))
        // 58 days after the original save, but only 29 days after the last launch.
        assertNotNull(SessionStore.load(storage, nowMillis = start + 58 * day))
        assertNull(SessionStore.load(storage, nowMillis = start + 88 * day))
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

        SessionStore.save(
            storage,
            SavedSession("", "9800000001", Roles.CUSTOMER, savedAtMillis = start),
            nowMillis = start,
        )

        assertNull(storage.value)
    }

    @Test
    fun clockRollbackDoesNotExtendTheSession() {
        val storage = FakeSessionStorage()
        SessionStore.save(storage, tokenSession(), nowMillis = start)

        assertNull(SessionStore.load(storage, nowMillis = start - day))
    }

    @Test
    fun liveAccessTokenSkipsServerResume() {
        val session = tokenSession(accessExpiresAt = start + hour)

        assertEquals(false, SessionStore.needsServerRefresh(session, start + 30 * 60 * 1000L))
        assertEquals(true, SessionStore.needsServerRefresh(session, start + hour))
    }

    @Test
    fun tokenlessSessionNeverCallsServer() {
        val session = SavedSession("user_1", "9800000001", Roles.CUSTOMER, savedAtMillis = start)

        assertEquals(false, SessionStore.needsServerRefresh(session, start + hour))
    }

    @Test
    fun sessionWithRefreshTokenButNoAccessTokenRefreshesOnServer() {
        val session = tokenSession().copy(accessToken = "", accessExpiresAtMillis = 0L)

        assertEquals(true, SessionStore.needsServerRefresh(session, start))
    }
}
