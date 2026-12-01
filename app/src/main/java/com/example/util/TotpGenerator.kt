package com.example.util

import java.nio.ByteBuffer
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object TotpGenerator {

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /**
     * Extracts the first valid Base32 TOTP setup key (with or without spaces/hyphens)
     * from arbitrary page text.
     */
    fun extractBase32Secret(text: String): String? {
        if (text.isBlank()) return null
        val groupedRegex = Regex("""\b(?:[A-Za-z2-7]{4}[\s-]+){3,9}[A-Za-z2-7]{2,4}\b""")
        val grouped = groupedRegex.find(text)?.value
            ?.replace(Regex("""[\s-]+"""), "")
            ?.uppercase(Locale.ROOT)
        if (!grouped.isNullOrBlank() && grouped.length in 16..40) {
            return grouped
        }

        val contiguousRegex = Regex("""\b[A-Z2-7]{16,40}\b""")
        return contiguousRegex.find(text)?.value
    }

    /**
     * Generates an RFC 6238 6-digit TOTP code using HMAC-SHA1 (30-second time step).
     */
    fun generateCode(base32Secret: String, timeMillis: Long = System.currentTimeMillis()): String {
        val keyBytes = decodeBase32(base32Secret)
        if (keyBytes.isEmpty()) return ""

        val timeStep = timeMillis / 1000L / 30L
        val counterBytes = ByteBuffer.allocate(8).putLong(timeStep).array()

        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val otp = binary % 1_000_000
        return otp.toString().padStart(6, '0')
    }

    internal fun decodeBase32(input: String): ByteArray {
        val clean = input.uppercase(Locale.ROOT)
            .replace(Regex("""[\s=-]"""), "")
        if (clean.isEmpty()) return ByteArray(0)

        val out = ArrayList<Byte>((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0

        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }
}
