// SPDX-License-Identifier: AGPL-3.0-or-later
// Behaviour of Juggluco@81f5968 (account ID fold) and JugglucoNG-pr230@7db7c34 (typed number), cited by line below.
package io.github.muelli.freistil.protocol.identity

/**
 * Turns a LibreView account ID into the receiver ID that the sensor is activated with.
 *
 * A sensor that another app started with an account ID answers only to that ID.
 */
object Libre3AccountId {

    /** The account ID buffer is 36 bytes. The text is padded with zero bytes up to this size. */
    private const val BUFFER_SIZE = 36 // Juggluco@81f5968:Common/src/main/cpp/settings/settings.hpp:292

    /** Same fold as the install ID. Juggluco overflows the unsigned 32 bit value the same way. */
    private const val FOLD_MULTIPLIER = 0x811C9DC5.toInt() // Juggluco@81f5968:Common/src/main/cpp/settings/javasettings.cpp:1059-1068

    /**
     * Returns the receiver ID for [text], or null when the text is not usable.
     *
     * A typed number is the ID itself. Any other text is folded over a zero padded buffer.
     */
    fun receiverIdOf(text: String): Int? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        // A typed number is the ID itself. An out of range number is refused, not folded.
        if (trimmed.all { it in '0'..'9' }) {
            // Juggluco@81f5968:Common/src/main/cpp/settings/javasettings.cpp:1064-1071 (unsigned 32 bit value)
            // JugglucoNG-pr230@7db7c34:Common/src/mobile/java/tk/glucodata/ui/LibreViewSettingsScreen.kt:139-147
            val number = trimmed.toLongOrNull() ?: return null
            return if (number in 1..0xFFFFFFFFL) number.toInt() else null
        }
        if (trimmed.length > BUFFER_SIZE || trimmed.any { it.code !in 0x21..0x7E }) return null
        val buffer = ByteArray(BUFFER_SIZE)
        trimmed.forEachIndexed { index, char -> buffer[index] = char.code.toByte() }
        // The fold runs over all 36 bytes, so the zero padding changes the result.
        // Juggluco@81f5968:Common/src/main/cpp/settings/javasettings.cpp:1059-1068 (loop over the 36 bytes)
        var value = 0
        for (byte in buffer) {
            value = (value * FOLD_MULTIPLIER) xor byte.toInt()
        }
        // The frame uses the low 32 bits. Zero is not a usable ID.
        // Juggluco@81f5968:Common/src/main/cpp/libre3/dp_activation.hpp:69
        return value.takeIf { it != 0 }
    }
}
