package com.ridecomp.core.testing

import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/** Signs files as scripts/sign-events.sh does, with a key of its own. */
public class TestSigner {
    private val keys = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    public val publicKey: String = Base64.getEncoder().encodeToString(keys.public.encoded)

    public fun sign(path: String, text: String, serial: Long = 1): ByteArray {
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(keys.private)
            update("$path\n$serial\n$text".toByteArray())
            Base64.getEncoder().encodeToString(sign())
        }
        return "$serial $signature\n$text".toByteArray()
    }
}
