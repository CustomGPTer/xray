// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.pack

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Checks the daily pack really came from torusapps.com. The site signs index.json with a private key that
 * never leaves Cloudflare; only the public half is built into X-Ray. A pack that fails is thrown away.
 */
object PackVerifier {
    /** https://torusapps.com/xray/pack/pack.pub */
    const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEdHfW823pnlLjILMHzn5JNPqKYN8hDGYVmwfNa5HI+4PBMIMJ/ippJn8/xDwjuRTT6IBJPUcHJcSn4FHX1dFisw=="

    private val key: PublicKey by lazy { publicKey(PUBLIC_KEY) }

    /** Tests only: sign packs with their own key. */
    @Volatile internal var testKey: PublicKey? = null

    fun publicKey(b64: String): PublicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(b64)))

    /** [sigB64] is the site's raw 64-byte (r‖s) ECDSA signature, base64. */
    fun verify(data: ByteArray, sigB64: String, pub: PublicKey = testKey ?: key): Boolean = runCatching {
        val raw = Base64.getDecoder().decode(sigB64.trim())
        val der = if (raw.size == 64) rawToDer(raw) else raw
        Signature.getInstance("SHA256withECDSA").run { initVerify(pub); update(data); verify(der) }
    }.getOrDefault(false)

    fun rawToDer(raw: ByteArray): ByteArray {
        fun int(b: ByteArray): ByteArray { val v = BigInteger(1, b).toByteArray(); return byteArrayOf(0x02, v.size.toByte()) + v }
        val body = int(raw.copyOfRange(0, 32)) + int(raw.copyOfRange(32, 64))
        return ByteArrayOutputStream().apply { write(0x30); write(body.size); write(body) }.toByteArray()
    }

    fun sha256(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
