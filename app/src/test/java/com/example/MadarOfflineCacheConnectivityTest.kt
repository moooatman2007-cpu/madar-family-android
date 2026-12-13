package com.example.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class MadarOfflineCacheConnectivityTest {

    @Test
    fun `network transport exceptions are recognized for cache fallback`() {
        assertTrue(MadarOfflineCache.isConnectivityFailure(UnknownHostException("offline")))
        assertTrue(MadarOfflineCache.isConnectivityFailure(SocketTimeoutException("timed out")))
        assertTrue(MadarOfflineCache.isConnectivityFailure(IOException("network unavailable")))
        assertTrue(
            MadarOfflineCache.isConnectivityFailure(
                IllegalStateException("repository failure", UnknownHostException("offline")),
            ),
        )
    }

    @Test
    fun `authorization and programming errors never trigger stale cache fallback`() {
        assertFalse(MadarOfflineCache.isConnectivityFailure(IllegalStateException("JWT expired")))
        assertFalse(MadarOfflineCache.isConnectivityFailure(SecurityException("permission denied")))
        assertFalse(MadarOfflineCache.isConnectivityFailure(IllegalArgumentException("invalid identifier")))
        assertFalse(MadarOfflineCache.isConnectivityFailure(IllegalStateException("RLS denied")))
    }
}
