// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP6, rule 3). Read-only for the implementing worker.
// Property tests only: no constants are invented here. The golden vectors for ECDSA verification
// with real sensor certificates are in the ported Libre3SensorCertTest.
package io.github.muelli.freistil.protocol.crypto

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.ECPrivateKeySpec

class Libre3EcTest {

    @Test
    fun aGeneratedKeyPairHasTheExpectedShape() {
        val pair = libre3P256GenerateKeyPair()
        assertThat(pair.privateScalarBE.size).isEqualTo(32)
        assertThat(pair.publicKey65.size).isEqualTo(65)
        assertThat(pair.publicKey65[0]).isEqualTo(0x04.toByte())
    }

    @Test
    fun twoGeneratedKeyPairsDiffer() {
        val a = libre3P256GenerateKeyPair()
        val b = libre3P256GenerateKeyPair()
        assertThat(a.privateScalarBE.contentEquals(b.privateScalarBE)).isFalse()
    }

    @Test
    fun aGeneratedKeyPairIsValidKeyMaterial() {
        val pair = libre3P256GenerateKeyPair()
        // Must not throw.
        libre3P256ValidateKeyMaterial(pair.privateScalarBE, pair.publicKey65)
    }

    @Test
    fun bothSidesOfAnEcdhAgreementComputeTheSameSecret() {
        val a = libre3P256GenerateKeyPair()
        val b = libre3P256GenerateKeyPair()
        val ab = libre3P256SharedSecret(a.privateScalarBE, b.publicKey65)
        val ba = libre3P256SharedSecret(b.privateScalarBE, a.publicKey65)
        assertThat(ab.size).isEqualTo(32)
        assertThat(ab.contentEquals(ba)).isTrue()
    }

    @Test
    fun aSignatureMadeWithTheMatchingKeyVerifies() {
        val pair = libre3P256GenerateKeyPair()
        val payload = "sensor certificate body".toByteArray()
        val der = signDer(pair, payload)
        assertThat(libre3VerifyEcdsaSha256(pair.publicKey65, payload, der)).isTrue()
    }

    @Test
    fun aSignatureOverOtherBytesDoesNotVerify() {
        val pair = libre3P256GenerateKeyPair()
        val der = signDer(pair, "original".toByteArray())
        assertThat(libre3VerifyEcdsaSha256(pair.publicKey65, "tampered".toByteArray(), der)).isFalse()
    }

    @Test
    fun aSignatureByAnotherKeyDoesNotVerify() {
        val signer = libre3P256GenerateKeyPair()
        val other = libre3P256GenerateKeyPair()
        val payload = "payload".toByteArray()
        assertThat(libre3VerifyEcdsaSha256(other.publicKey65, payload, signDer(signer, payload))).isFalse()
    }

    @Test
    fun anUnreadableSignatureIsFalseNotAThrow() {
        val pair = libre3P256GenerateKeyPair()
        assertThat(libre3VerifyEcdsaSha256(pair.publicKey65, byteArrayOf(1, 2, 3), byteArrayOf(0x30, 0x01))).isFalse()
    }

    /** Signs with the JVM's own provider, so the test does not depend on the code under test. */
    private fun signDer(pair: Libre3P256KeyPairBytes, payload: ByteArray): ByteArray {
        val params = java.security.AlgorithmParameters.getInstance("EC").apply {
            init(java.security.spec.ECGenParameterSpec("secp256r1"))
        }.getParameterSpec(java.security.spec.ECParameterSpec::class.java)
        val key = KeyFactory.getInstance("EC")
            .generatePrivate(ECPrivateKeySpec(BigInteger(1, pair.privateScalarBE), params))
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(key)
            update(payload)
            sign()
        }
    }
}
