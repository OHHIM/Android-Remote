package com.androidremote.app.tv.adb

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64

class AdbKeyTest {

    private val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val publicKey = keyPair.public as RSAPublicKey

    private fun decode(payload: ByteArray): Pair<ByteBuffer, String> {
        val text = String(payload, Charsets.US_ASCII)
        val space = text.indexOf(' ')
        val struct = Base64.getDecoder().decode(text.substring(0, space))
        return ByteBuffer.wrap(struct).order(ByteOrder.LITTLE_ENDIAN) to text.substring(space + 1)
    }

    private fun readLittleEndian(buffer: ByteBuffer, size: Int): BigInteger {
        val bytes = ByteArray(size).also { buffer.get(it) }
        return BigInteger(1, bytes.reversedArray())
    }

    @Test
    fun `public key has the android_pubkey layout`() {
        val (struct, rest) = decode(encodeAdbPublicKey(publicKey, "me@phone"))
        assertEquals(524, struct.remaining())
        assertEquals(64, struct.int)
        val n0inv = struct.int.toLong() and 0xFFFFFFFFL
        val modulus = readLittleEndian(struct, 256)
        val rr = readLittleEndian(struct, 256)
        val exponent = struct.int

        assertEquals(publicKey.modulus, modulus)
        val r32 = BigInteger.ONE.shiftLeft(32)
        // n0inv * n == -1 (mod 2^32)
        assertEquals(r32.subtract(BigInteger.ONE), BigInteger.valueOf(n0inv).multiply(modulus).mod(r32))
        assertEquals(BigInteger.ONE.shiftLeft(4096).mod(modulus), rr)
        assertEquals(publicKey.publicExponent.toInt(), exponent)
        assertEquals("me@phone\u0000", rest)
    }

    @Test
    fun `little-endian padding keeps short values at full width`() {
        assertArrayEquals(byteArrayOf(1, 0, 0, 0), littleEndian(BigInteger.ONE, 4))
        assertArrayEquals(byteArrayOf(0x34, 0x12, 0, 0), littleEndian(BigInteger.valueOf(0x1234), 4))
        // A value whose top bit is set gets a sign byte from BigInteger; it must be dropped.
        assertArrayEquals(byteArrayOf(-1, -1), littleEndian(BigInteger.valueOf(0xFFFF), 2))
    }

    @Test
    fun `signature input is the SHA-1 DigestInfo prefix and the token`() {
        val token = ByteArray(20) { it.toByte() }
        val input = adbSignatureInput(token)
        assertEquals(35, input.size)
        assertEquals(0x30, input[0].toInt())
        assertEquals(0x14, input[14].toInt())
        assertArrayEquals(token, input.copyOfRange(15, 35))
    }

    @Test
    fun `NONEwithRSA over the signature input equals SHA1withRSA over the same digest`() {
        // adbd verifies with RSA_verify(NID_sha1, token): the token is treated as a SHA-1 digest.
        // A JVM key shows both forms produce the same PKCS#1 v1.5 signature for a real digest.
        val message = "hello".toByteArray()
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(message)
        val viaNone = Signature.getInstance("NONEwithRSA").run {
            initSign(keyPair.private); update(adbSignatureInput(digest)); sign()
        }
        val viaSha1 = Signature.getInstance("SHA1withRSA").run {
            initSign(keyPair.private); update(message); sign()
        }
        assertArrayEquals(viaSha1, viaNone)
        assertTrue(viaNone.size == 256)
    }
}
