// SPDX-License-Identifier: AGPL-3.0-or-later
// Adapted from AndroidAPS-pr5446@1d4cb5d: crypto/Libre3Ec.kt (commonMain) merged with crypto/Libre3EcAndroid.kt (androidMain); expect/actual removed; libre3P256ScalarMultiply left for WP7.
package io.github.muelli.freistil.protocol.crypto

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec
import javax.crypto.KeyAgreement

/**
 * A P-256 key pair as plain bytes.
 *
 * @param privateScalarBE the private scalar, 32 bytes, high byte first.
 * @param publicKey65 the public point, 65 bytes, `0x04` then X then Y.
 */
internal class Libre3P256KeyPairBytes(val privateScalarBE: ByteArray, val publicKey65: ByteArray)

/** The two coordinates of a point, each in the seventy byte window the first pairing uses. */
internal class Libre3P256Window70(val x70: ByteArray, val y70: ByteArray)

/**
 * The elliptic curve work this driver needs, on the platform it is running on.
 *
 * Everything around these five calls - the message shapes, the DER wrapping, the checks on sizes
 * and on the leading `0x04`, the rule that a first pairing key pair has no ordinary shared secret -
 * is shared code. Only the curve arithmetic itself is asked of the platform.
 *
 * ⚠️ None of these may answer with something made up. A wrong point or a wrong secret does not
 * fail loudly, it pairs wrongly, and a wrongly paired sensor can report a glucose value that is
 * not the one the body has. Where a platform cannot do one of these, it must throw
 * [Libre3CryptoException] saying so, which stops the pairing where it stands.
 *
 * The Android half of the curve work, the same `java.security` calls the driver always made. The
 * only change is that keys arrive and leave as bytes, so the shared code never holds a JVM key.
 */

/** 32 bytes, the size of one P-256 coordinate and of a private scalar. */
private const val COORDINATE_SIZE = 32

/** 65 bytes, an uncompressed point: `0x04` then X then Y. */
private const val PUBLIC_KEY_SIZE = 65

/** The P-256 numbers, asked of the phone's own provider without making a key. */
private fun curveParameters(): ECParameterSpec {
    val parameters = AlgorithmParameters.getInstance("EC")
    parameters.init(ECGenParameterSpec("secp256r1"))
    return parameters.getParameterSpec(ECParameterSpec::class.java)
}

private fun publicKeyFor(point65: ByteArray, parameters: ECParameterSpec): ECPublicKey {
    val x = BigInteger(1, point65.copyOfRange(1, 1 + COORDINATE_SIZE))
    val y = BigInteger(1, point65.copyOfRange(1 + COORDINATE_SIZE, PUBLIC_KEY_SIZE))
    return KeyFactory.getInstance("EC")
        .generatePublic(ECPublicKeySpec(ECPoint(x, y), parameters)) as ECPublicKey
}

/** A big number as a fixed width coordinate, high byte first. */
private fun fixedLength(value: ByteArray): ByteArray {
    // A big number can carry a leading zero byte for its sign, or be shorter than the curve.
    val trimmed =
        if (value.size > COORDINATE_SIZE) value.copyOfRange(value.size - COORDINATE_SIZE, value.size) else value
    return ByteArray(COORDINATE_SIZE - trimmed.size) + trimmed
}

/**
 * A fresh random key pair, from the platform's own secure random.
 */
internal fun libre3P256GenerateKeyPair(): Libre3P256KeyPairBytes {
    val generator = KeyPairGenerator.getInstance("EC")
    generator.initialize(ECGenParameterSpec("secp256r1"))
    val pair = generator.generateKeyPair()
    val point = (pair.public as ECPublicKey).w
    val public65 = byteArrayOf(0x04) +
        fixedLength(point.affineX.toByteArray()) +
        fixedLength(point.affineY.toByteArray())
    val scalar = fixedLength((pair.private as ECPrivateKey).s.toByteArray())
    return Libre3P256KeyPairBytes(privateScalarBE = scalar, publicKey65 = public65)
}

/**
 * Checks that a scalar and a point are usable key material of the P-256 curve.
 *
 * This is what building the two keys through the phone's security provider used to do as a side
 * effect: a scalar outside the group order, or a point that is not on the curve, was refused
 * there. It is stated on purpose now, so the refusal cannot be lost in a port.
 *
 * @throws Libre3CryptoException when either is not usable.
 */
internal fun libre3P256ValidateKeyMaterial(privateScalarBE: ByteArray, publicPoint65: ByteArray) {
    val parameters = curveParameters()
    try {
        KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(1, privateScalarBE), parameters))
        publicKeyFor(publicPoint65, parameters)
    } catch (e: GeneralSecurityException) {
        throw Libre3CryptoException("this key material does not belong to the P-256 curve: ${e.message}")
    }
}

/**
 * The ECDH shared secret of this phone's scalar and the sensor's point.
 *
 * @param privateScalarBE 32 bytes, high byte first.
 * @param peerPoint65 65 bytes, `0x04` then X then Y. The caller has already checked the shape.
 * @return the raw X coordinate of the product point, which is what `KeyAgreement("ECDH")` gives.
 */
internal fun libre3P256SharedSecret(privateScalarBE: ByteArray, peerPoint65: ByteArray): ByteArray {
    val parameters = curveParameters()
    val privateKey = KeyFactory.getInstance("EC")
        .generatePrivate(ECPrivateKeySpec(BigInteger(1, privateScalarBE), parameters))
    val agreement = KeyAgreement.getInstance("ECDH")
    agreement.init(privateKey)
    agreement.doPhase(publicKeyFor(peerPoint65, parameters), true)
    return agreement.generateSecret()
}

/**
 * True when [derSignature] over [payload] was made by the key whose point is [signerPoint65].
 *
 * @param derSignature SHA-256 with ECDSA, in the tagged form, as `Libre3SensorCert` builds it.
 * @return false, never a throw, when the platform cannot read the key or the signature. A key this
 *   phone cannot read is not a verified one.
 */
internal fun libre3VerifyEcdsaSha256(
    signerPoint65: ByteArray,
    payload: ByteArray,
    derSignature: ByteArray,
): Boolean =
    try {
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(publicKeyFor(signerPoint65, curveParameters()))
        verifier.update(payload)
        verifier.verify(derSignature)
    } catch (_: GeneralSecurityException) {
        // A key or a signature this phone's provider cannot read is not a verified one.
        false
    }
