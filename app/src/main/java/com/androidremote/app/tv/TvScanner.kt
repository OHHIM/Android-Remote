package com.androidremote.app.tv

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address

/** A TV offered for pairing. */
data class FoundTv(
    val name: String,
    val host: String,
    /** Its entry from the network's own announcements (mDNS), if it announced itself. */
    val discovered: DiscoveredTv? = null,
)

/**
 * Finds TVs that don't announce themselves (or whose announcements a VPN or router blocks) by
 * trying the pairing port on every address of the phone's Wi-Fi. Nothing shows on the TV: the
 * code only appears once pairing is started.
 */
class TvScanner(private val certManager: CertManager, private val networks: NetworkMonitor, private val trace: Trace) {

    suspend fun scan(): List<FoundTv> {
        val network = networks.currentWifi()
        val own = networks.wifiAddress(network)
        if (own == null) {
            trace("Wi-Fi scan: the phone has no Wi-Fi address")
            return emptyList()
        }
        val hosts = hostsNear(own)
        val open = openHosts(hosts) { tcpReachable(it, PairingClient.PAIRING_PORT, network, PROBE_TIMEOUT_MS) }
        trace("Wi-Fi scan: tried ${hosts.size} addresses, TVs at ${open.ifEmpty { listOf("none") }.joinToString()}")
        return open.map { host -> FoundTv(nameOf(host), host) }
    }

    /** The name in the TV's certificate, or "" if it can't be read. */
    private suspend fun nameOf(host: String): String = try {
        certManager.connect(host, PairingClient.PAIRING_PORT, pinnedFingerprint = null, network = networks.currentWifi(), trace = {})
            .use { CertSubject.nameAndMac(it.serverCert).first }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        trace("Wi-Fi scan: no name from $host (${e.describe()})")
        ""
    }

    private companion object {
        /** How long one address gets to answer. A TV on Wi-Fi can need a few hundred ms. */
        const val PROBE_TIMEOUT_MS = 800
    }
}

/** How many addresses are tried at once. */
private const val PARALLEL_PROBES = 48

/** The [hosts] for which the blocking [probe] is true, in order. */
internal suspend fun openHosts(hosts: List<String>, probe: (String) -> Boolean): List<String> = coroutineScope {
    val slots = Semaphore(PARALLEL_PROBES)
    hosts.map { host ->
        async { slots.withPermit { host.takeIf { withContext(Dispatchers.IO) { probe(host) } } } }
    }.awaitAll().filterNotNull()
}

/**
 * The other addresses in the same /24 as [own]: what home routers use. Larger networks are not
 * scanned beyond it, and public addresses not at all.
 */
internal fun hostsNear(own: Inet4Address): List<String> {
    if (!own.isSiteLocalAddress) return emptyList()
    val address = own.hostAddress.orEmpty()
    val prefix = address.substringBeforeLast('.')
    return (1..254).map { "$prefix.$it" }.filter { it != address }
}

/** TVs that [announced] themselves, then those only the scan found. One entry per address. */
fun mergeFound(announced: List<DiscoveredTv>, scanned: List<FoundTv>): List<FoundTv> =
    (announced.map { FoundTv(it.name, it.host, it) } + scanned).distinctBy { it.host }
