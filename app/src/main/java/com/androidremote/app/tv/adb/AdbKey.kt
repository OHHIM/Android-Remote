package com.androidremote.app.tv.adb

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64

/** DER prefix of a SHA-1 DigestInfo: adb signs its 20-byte token as if it were a SHA-1 digest. */
private val SHA1_DIGEST_INFO = byteArrayOf(
    0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14,
)

/** Modulus size of an ADB key in bytes (RSA 2048). */
private const val MODULUS_BYTES = 256

/**
 * What gets PKCS#1-padded and signed for an AUTH token: the SHA-1 DigestInfo prefix followed by
 * the token. Signing this with "NONEwithRSA" equals adb's `RSA_sign(NID_sha1, token)`.
 */
fun adbSignatureInput(token: ByteArray): ByteArray = SHA1_DIGEST_INFO + token

/**
 * The public key in the form adbd stores (AOSP libcrypto_utils android_pubkey): little-endian
 * 32-bit words — modulus size in words, n0inv = -(n^-1) mod 2^32, the modulus (little-endian),
 * rr = (2^2048)^2 mod n (little-endian), the exponent — base64-encoded, then " name" and a NUL.
 */
fun encodeAdbPublicKey(key: RSAPublicKey, name: String): ByteArray {
    val n = key.modulus
    require(n.bitLength() <= MODULUS_BYTES * 8) { "ADB keys are RSA 2048" }
    val r32 = BigInteger.ONE.shiftLeft(32)
    val n0inv = r32.subtract(n.mod(r32).modInverse(r32)).toLong().toInt()
    val rr = BigInteger.ONE.shiftLeft(MODULUS_BYTES * 8 * 2).mod(n)
    val struct = ByteBuffer.allocate(4 + 4 + MODULUS_BYTES + MODULUS_BYTES + 4).order(ByteOrder.LITTLE_ENDIAN).apply {
        putInt(MODULUS_BYTES / 4)
        putInt(n0inv)
        put(littleEndian(n, MODULUS_BYTES))
        put(littleEndian(rr, MODULUS_BYTES))
        putInt(key.publicExponent.toInt())
    }.array()
    return (Base64.getEncoder().encodeToString(struct) + " " + name + "\u0000").toByteArray(Charsets.US_ASCII)
}

/** [value] as exactly [size] little-endian bytes. */
internal fun littleEndian(value: BigInteger, size: Int): ByteArray {
    val bigEndian = value.toByteArray() // may carry a leading sign byte
    val out = ByteArray(size)
    for (i in 0 until minOf(size, bigEndian.size)) out[i] = bigEndian[bigEndian.size - 1 - i]
    return out
}

/**
 * This phone's ADB key, kept in AndroidKeyStore under its own alias so the TV's
 * "Always allow from this computer" keeps working across app updates.
 */
class AdbKey {

    private val keyStore: KeyStore by lazy { KeyStore.getInstance(KEYSTORE).apply { load(null) } }

    /** Generates the key on first use (slow: call off the main thread). */
    @Synchronized
    fun publicKey(): RSAPublicKey {
        if (!keyStore.containsAlias(ALIAS)) generate()
        return keyStore.getCertificate(ALIAS).publicKey as RSAPublicKey
    }

    /** The AUTH SIGNATURE payload for [token]. */
    fun sign(token: ByteArray): ByteArray {
        publicKey()
        val privateKey = keyStore.getKey(ALIAS, null) as PrivateKey
        return Signature.getInstance("NONEwithRSA").run {
            initSign(privateKey)
            update(adbSignatureInput(token))
            sign()
        }
    }

    /** The AUTH RSAPUBLICKEY payload. */
    fun publicKeyPayload(): ByteArray = encodeAdbPublicKey(publicKey(), NAME)

    private fun generate() {
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
            .setKeySize(MODULUS_BYTES * 8)
            .setDigests(KeyProperties.DIGEST_NONE)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, KEYSTORE).apply { initialize(spec) }.generateKeyPair()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "adb"
        /** Shown by the TV in its "Allow USB debugging?" prompt. */
        const val NAME = "android-remote@phone"
    }
}
