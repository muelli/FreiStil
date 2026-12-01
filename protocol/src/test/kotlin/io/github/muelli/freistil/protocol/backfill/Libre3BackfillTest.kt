// SPDX-License-Identifier: AGPL-3.0-or-later
// Written by the lead before the implementation (WP5b, rule 3). Read-only for the implementing worker.
// Vectors: LibreCRKit@a86b92f:Tests/LibreCRKitTests/DataPlaneTests.swift lines 113-133 and 569-608.
// Clinical layout: LibreCRKit@a86b92f:Sources/LibreCRKit/DataPlane/ClinicalReadingRecord.swift lines 13-22, 122-126.
package io.github.muelli.freistil.protocol.backfill

import com.google.common.truth.Truth.assertThat
import io.github.muelli.freistil.protocol.crypto.Libre3DataPlaneCrypto
import io.github.muelli.freistil.protocol.crypto.Libre3PacketKind
import io.github.muelli.freistil.protocol.gatt.Libre3BluetoothUuids
import io.github.muelli.freistil.protocol.parse.Libre3DataFrame
import io.github.muelli.freistil.protocol.parse.Libre3ParseException
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class Libre3BackfillTest {

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    private fun raw(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test
    fun aHistoricalPageParses() {
        val page = Libre3HistoricalPage.parse(raw("8e0369006b006d006b0069006e00"))
        assertThat(page.startLifeCount).isEqualTo(910)
        assertThat(page.endLifeCount).isEqualTo(935)
        assertThat(page.values).containsExactly(105, 107, 109, 107, 105, 110).inOrder()
        assertThat(page.samples.map { it.lifeCount }).containsExactly(910, 915, 920, 925, 930, 935).inOrder()
        assertThat(page.samples.map { it.rawValue }).containsExactly(105, 107, 109, 107, 105, 110).inOrder()
        assertThat(page.samples[0].glucoseMgdl).isEqualTo(105)
    }

    @Test
    fun aHistoricalPageOfTheWrongSizeIsRefused() {
        assertThrows<Libre3ParseException> { Libre3HistoricalPage.parse(ByteArray(13)) }
    }

    @Test
    fun backfillSortsPagesAndFindsGaps() {
        val first = Libre3HistoricalPage.parse(raw("8e0369006b006d006b0069006e00"))
        val second = Libre3HistoricalPage.parse(raw("ac036f00710070006c006a006b00"))
        val third = Libre3HistoricalPage.parse(raw("e803780079007a007b007c007d00"))

        val backfill = Libre3HistoricalBackfill()
        backfill.append(second)
        backfill.append(first)
        assertThat(backfill.firstLifeCount).isEqualTo(910)
        assertThat(backfill.lastLifeCount).isEqualTo(965)
        assertThat(backfill.isContiguous).isTrue()
        assertThat(backfill.gaps).isEmpty()
        assertThat(backfill.samples.map { it.lifeCount })
            .containsExactly(910, 915, 920, 925, 930, 935, 940, 945, 950, 955, 960, 965).inOrder()

        backfill.append(third)
        assertThat(backfill.isContiguous).isFalse()
        assertThat(backfill.gaps).containsExactly(Libre3BackfillGap(afterLifeCount = 965, beforeLifeCount = 1000))
    }

    @Test
    fun anEmptyBackfillHasNoRange() {
        val backfill = Libre3HistoricalBackfill()
        assertThat(backfill.firstLifeCount).isNull()
        assertThat(backfill.lastLifeCount).isNull()
        assertThat(backfill.gaps).isEmpty()
    }

    @Test
    fun aLiveHistoricalPacketDecryptsWithItsChannelKind() {
        val crypto = Libre3DataPlaneCrypto(kEnc = raw("7c536d2ec3c76c741a776de85596959d"), ivEnc = raw("00000000bcc696a2"))
        val frame = Libre3DataFrame.parse(raw("4637aa722274876d69a34f20096c49adced70100"))
        val packet = Libre3DataPlaneChannels.decrypt(crypto, Libre3BluetoothUuids.HISTORIC_DATA, frame)
        assertThat(frame.sequenceNumber).isEqualTo(0x0001)
        assertThat(packet.kind).isEqualTo(Libre3PacketKind.KIND_4)
        assertThat(hex(packet.plaintext)).isEqualTo("98036d006b0069006e006a006500")
        val page = Libre3HistoricalPage.parse(packet.plaintext)
        assertThat(page.startLifeCount).isEqualTo(920)
        assertThat(page.values).containsExactly(109, 107, 105, 110, 106, 101).inOrder()
    }

    @Test
    fun channelsMapToTheirPreferredKinds() {
        assertThat(Libre3DataPlaneChannels.preferredKind(Libre3BluetoothUuids.PATCH_STATUS)).isEqualTo(Libre3PacketKind.KIND_2)
        assertThat(Libre3DataPlaneChannels.preferredKind(Libre3BluetoothUuids.GLUCOSE_DATA)).isEqualTo(Libre3PacketKind.KIND_3)
        assertThat(Libre3DataPlaneChannels.preferredKind(Libre3BluetoothUuids.HISTORIC_DATA.lowercase())).isEqualTo(Libre3PacketKind.KIND_4)
        assertThat(Libre3DataPlaneChannels.preferredKind(Libre3BluetoothUuids.CLINICAL_DATA)).isNull()
        assertThat(Libre3DataPlaneChannels.preferredKind(Libre3BluetoothUuids.EVENT_LOG)).isNull()
    }

    @Test
    fun aClinicalRecordFollowsTheDocumentedLayout() {
        // Words 0..6, little endian: lifeCount, three raw channels, reserved, current, historic.
        val words = intArrayOf(1234, 0x0101, 0x0202, 0x0E03, 0, 140, 120)
        val plain = ByteArray(14) { i -> ((words[i / 2] shr (8 * (i % 2))) and 0xFF).toByte() }
        val record = Libre3ClinicalRecord.parse(plain)
        assertThat(record.lifeCount).isEqualTo(1234)
        assertThat(record.rawSensorWord1).isEqualTo(0x0101)
        assertThat(record.rawSensorWord2).isEqualTo(0x0202)
        assertThat(record.rawSensorWord3).isEqualTo(0x0E03)
        assertThat(record.reservedWord).isEqualTo(0)
        assertThat(record.currentGlucoseRaw).isEqualTo(140)
        assertThat(record.historicGlucoseRaw).isEqualTo(120)
        assertThat(record.currentGlucoseMgdl).isEqualTo(140)
        assertThat(record.historicGlucoseMgdl).isEqualTo(120)
    }

    @Test
    fun theClinicalHistoricLifeCountIsSnappedSeventeenMinutesBack() {
        fun recordAt(lifeCount: Int) = Libre3ClinicalRecord.parse(ByteArray(14).also {
            it[0] = (lifeCount and 0xFF).toByte(); it[1] = (lifeCount shr 8).toByte()
        })
        assertThat(recordAt(1234).historicLifeCountEstimate).isEqualTo(1215)
        assertThat(recordAt(17).historicLifeCountEstimate).isEqualTo(0)
        assertThat(recordAt(16).historicLifeCountEstimate).isNull()
    }

    @Test
    fun aClinicalRecordOfTheWrongSizeIsRefused() {
        assertThrows<Libre3ParseException> { Libre3ClinicalRecord.parse(ByteArray(15)) }
    }
}
