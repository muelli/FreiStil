// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil.store

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.room.Room
import io.github.muelli.freistil.protocol.identity.Libre3SensorStore
import io.github.muelli.freistil.store.readings.Libre3ReadingRepository
import io.github.muelli.freistil.store.reminders.Libre3RemindersStore
import io.github.muelli.freistil.store.reminders.Libre3RoomRemindersStore
import io.github.muelli.freistil.store.notes.Libre3NotesStore
import io.github.muelli.freistil.store.notes.Libre3RoomNotesStore
import io.github.muelli.freistil.store.readings.Libre3ReadingsDataWatcher
import io.github.muelli.freistil.store.readings.Libre3ReadingsDatabase
import io.github.muelli.freistil.store.readings.Libre3ReadingsExportSource
import io.github.muelli.freistil.store.readings.Libre3ReadingsMirrorSource
import io.github.muelli.freistil.store.readings.Libre3ReadingsReader
import io.github.muelli.freistil.store.readings.Libre3ReadingsWriter
import io.github.muelli.freistil.store.readings.Libre3StoreBackfillState
import io.github.muelli.freistil.store.readings.Libre3StoreExportSource
import io.github.muelli.freistil.store.readings.Libre3StoreReadingsReader
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-256-GCM with a key kept in the Android Keystore. The key never leaves the Keystore. */
class Libre3KeystoreCipher(private val alias: String = DEFAULT_ALIAS) : Libre3ValueCipher {

    // A new random IV is made for each value. It is stored in front of the ciphertext.
    override fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val out = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(out)
    }

    // Any value that does not decode or verify reads as null.
    override fun decrypt(stored: String): String? {
        if (!stored.startsWith(PREFIX)) return null
        return try {
            val bytes = Base64.getDecoder().decode(stored.removePrefix(PREFIX))
            val iv = bytes.copyOfRange(0, IV_SIZE)
            val ciphertext = bytes.copyOfRange(IV_SIZE, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    // Loads the key from the Keystore. Creates it on first use.
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (store.containsAlias(alias)) {
            return store.getKey(alias, null) as SecretKey
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        const val DEFAULT_ALIAS = "freistil_store_v1"
        const val PREFIX = "v1:"
        private const val IV_SIZE = 12
        private const val TAG_BITS = 128
    }
}

/** Builds the sensor store of the app: the base file name, every string encrypted with the Keystore. */
object Libre3StoreFactory {
    val FILE_NAME: String = Libre3SensorStore.prefsFileName()
    const val READINGS_DB = "freistil-readings.db"
    const val BACKFILL_FILE = "freistil_backfill"

    @Volatile
    private var readingsDb: Libre3ReadingsDatabase? = null

    // One database per process. It uses the application context only.
    private fun readingsDatabase(context: Context): Libre3ReadingsDatabase =
        readingsDb ?: synchronized(this) {
            readingsDb ?: Room.databaseBuilder(
                context.applicationContext,
                Libre3ReadingsDatabase::class.java,
                READINGS_DB,
            ).build().also { readingsDb = it }
        }

    fun sensorStore(context: Context, cipher: Libre3ValueCipher = Libre3KeystoreCipher()): Libre3SensorStore =
        Libre3SensorStore(Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, FILE_NAME), cipher))

    /** Stores every record of the driver. Room stays inside this module. */
    fun readingsDataWatcher(context: Context): Libre3ReadingsDataWatcher =
        Libre3ReadingsDataWatcher(Libre3ReadingRepository(readingsDatabase(context).readings()))

    /** Read-only view of the usable readings for the screen. Room stays inside this module. */
    fun readingsReader(context: Context): Libre3ReadingsReader =
        Libre3StoreReadingsReader(readingsDatabase(context).readings())

    /** Gives every stored row for the export. Room stays inside this module. */
    fun exportSource(context: Context): Libre3ReadingsExportSource =
        Libre3StoreExportSource(readingsDatabase(context).readings())

    /** Gives the notes of the user. Same database as the readings. Room stays inside this module. */
    fun notesStore(context: Context): Libre3NotesStore = Libre3RoomNotesStore(readingsDatabase(context).notes())

    /** Gives the reminders of the user. Same database as the readings. Room stays inside this module. */
    fun remindersStore(context: Context): Libre3RemindersStore =
        Libre3RoomRemindersStore(readingsDatabase(context).reminders())

    /** Writes rows in one transaction, for the demo flavour (D73). Room stays inside this module. */
    fun readingsWriter(context: Context): Libre3ReadingsWriter = Libre3ReadingsWriter(readingsDatabase(context))

    /** Gives the rows for the mirror. Room stays inside this module. */
    fun mirrorSource(context: Context): Libre3ReadingsMirrorSource =
        Libre3StoreExportSource(readingsDatabase(context).readings())

    fun backfillState(context: Context, cipher: Libre3ValueCipher = Libre3KeystoreCipher()): Libre3StoreBackfillState =
        Libre3StoreBackfillState(
            readingsDatabase(context).readings(),
            Libre3EncryptedPrefs(Libre3SensorPrefsAndroid(context, BACKFILL_FILE), cipher),
        )
}
