package com.ridecomp.core.engine.site

import com.ridecomp.core.util.runCatchingCancellable
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** What a signed file of the site holds; one signed later has a higher [serial]. */
public data class SignedText(val serial: Long, val text: String)

/**
 * Opens files that the project signed on its own computer (D-400), so that whoever gets into the site, its domain or
 * the connection cannot put words of their own into the app. The first line is the serial and the signature (ECDSA
 * P-256 with SHA-256), the rest is the text. The signature also covers the serial and the path on the site.
 * [publicKey] is X.509 in Base64.
 */
public class SignedFiles(publicKey: String) {
    private val key by lazy {
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
    }

    /** Null unless the project signed exactly this [file] for [path]. Nothing of it is read before that is sure. */
    public fun open(path: String, file: ByteArray): SignedText? {
        val textAt = file.indexOf('\n'.code.toByte()) + 1
        val header = HEADER.matchEntire(String(file, 0, textAt, Charsets.ISO_8859_1)) ?: return null
        val (serial, signature) = header.destructured
        // Anything that goes wrong in here means: not signed.
        val isSigned = runCatchingCancellable {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(key)
                update("$path\n$serial\n".toByteArray())
                update(file, textAt, file.size - textAt)
                verify(Base64.getDecoder().decode(signature))
            }
        }.getOrDefault(false)
        return if (isSigned) SignedText(serial.toLong(), String(file, textAt, file.size - textAt)) else null
    }

    private companion object {
        val HEADER = Regex("""(\d{1,12}) ([A-Za-z0-9+/]{80,100}={0,2})\n""")
    }
}
