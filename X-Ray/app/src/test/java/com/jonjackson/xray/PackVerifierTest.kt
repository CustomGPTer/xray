// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray

import com.jonjackson.xray.core.pack.Bundles
import com.jonjackson.xray.core.pack.PackVerifier
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class PackVerifierTest {
    private val kp = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    /** The site signs with WebCrypto, which gives the raw 64-byte r‖s form; the phone must accept it. */
    private fun webCryptoSign(data: ByteArray): String {
        val raw = Signature.getInstance("SHA256withECDSAinP1363Format").run { initSign(kp.private); update(data); sign() }
        assertEquals(64, raw.size)
        return Base64.getEncoder().encodeToString(raw)
    }

    @Test fun acceptsTheSitesSignature() {
        val data = """{"v":1,"generated":"2026-11-28T10:00:00Z"}""".toByteArray()
        repeat(20) { assertTrue(PackVerifier.verify(data, webCryptoSign(data), kp.public)) }
    }

    @Test fun refusesAChangedPack() {
        val data = """{"v":1,"count":5000}""".toByteArray()
        val sig = webCryptoSign(data)
        assertFalse(PackVerifier.verify("""{"v":1,"count":5001}""".toByteArray(), sig, kp.public))
    }

    @Test fun refusesSomeoneElsesKey() {
        val data = "x".toByteArray()
        assertFalse(PackVerifier.verify(data, webCryptoSign(data)))
    }

    @Test fun builtInKeyLoads() { PackVerifier.publicKey(PackVerifier.PUBLIC_KEY) }

    @Test fun readsBundles() {
        val a = byteArrayOf(1, 2, 3); val b = byteArrayOf(9, 9)
        val head = """{"a":[0,3],"b":[3,2]}""".toByteArray()
        val bundle = byteArrayOf(0, 0, 0, head.size.toByte()) + head + a + b
        val m = Bundles.read(bundle)
        assertArrayEquals(a, m["a"]); assertArrayEquals(b, m["b"]); assertArrayEquals(b, Bundles.one(bundle, "b"))
    }
}
