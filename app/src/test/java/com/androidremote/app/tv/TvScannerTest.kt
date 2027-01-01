package com.androidremote.app.tv

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Inet4Address
import java.net.InetAddress

class TvScannerTest {
    private fun ip(address: String) = InetAddress.getByName(address) as Inet4Address

    @Test
    fun `scans the phone's own network without the phone itself`() {
        val hosts = hostsNear(ip("192.168.0.5"))
        assertEquals(253, hosts.size)
        assertTrue("192.168.0.11" in hosts)
        assertFalse("192.168.0.5" in hosts)
    }

    @Test
    fun `never scans public addresses`() {
        assertEquals(emptyList<String>(), hostsNear(ip("8.8.8.8")))
    }

    @Test
    fun `keeps only the addresses that answer`() = runBlocking {
        val hosts = hostsNear(ip("192.168.0.5"))
        assertEquals(listOf("192.168.0.11", "192.168.0.35"), openHosts(hosts) { it.endsWith(".11") || it.endsWith(".35") })
    }

    @Test
    fun `a TV found both ways is listed once, as announced`() {
        val announced = DiscoveredTv("jp", "192.168.0.11", 6466)
        val merged = mergeFound(listOf(announced), listOf(FoundTv("UnionTV", "192.168.0.11"), FoundTv("Bedroom", "192.168.0.20")))
        assertEquals(listOf(FoundTv("jp", "192.168.0.11", announced), FoundTv("Bedroom", "192.168.0.20")), merged)
    }
}
