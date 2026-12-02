// SPDX-License-Identifier: AGPL-3.0-or-later
// Writes glucose records to Health Connect with connect-client 1.1.0. The calls block the caller.
package io.github.muelli.freistil.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.BloodGlucose
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking

class Libre3HealthConnectClient(private val context: Context) : Libre3HealthClient, Libre3HealthReader {

    // Created on first use, after the SDK check.
    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    override fun canWrite(): Boolean {
        if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) return false
        val write = HealthPermission.getWritePermission(BloodGlucoseRecord::class)
        return runBlocking { client.permissionController.getGrantedPermissions().contains(write) }
    }

    override fun upsert(records: List<Libre3HealthRecord>) {
        runBlocking { client.insertRecords(records.map { toRecord(it) }) }
    }

    override fun delete(clientRecordIds: List<String>) {
        runBlocking { client.deleteRecords(BloodGlucoseRecord::class, emptyList(), clientRecordIds) }
    }

    override fun canRead(): Boolean {
        if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) return false
        val read = HealthPermission.getReadPermission(BloodGlucoseRecord::class)
        return runBlocking { client.permissionController.getGrantedPermissions().contains(read) }
    }

    // Reads every page. Each page gives a token for the next one, until none is left.
    override fun read(fromMs: Long, toMs: Long): List<Libre3OtherReading> = runBlocking {
        val range = TimeRangeFilter.between(Instant.ofEpochMilli(fromMs), Instant.ofEpochMilli(toMs))
        val out = mutableListOf<Libre3OtherReading>()
        var token: String? = null
        do {
            val request = ReadRecordsRequest<BloodGlucoseRecord>(timeRangeFilter = range, pageToken = token)
            val response = client.readRecords(request)
            response.records.mapTo(out) { toReading(it) }
            token = response.pageToken
        } while (token != null)
        out
    }

    companion object {
        fun toReading(r: BloodGlucoseRecord): Libre3OtherReading = Libre3OtherReading(
            packageName = r.metadata.dataOrigin.packageName,
            timeMs = r.time.toEpochMilli(),
            glucoseMgdl = r.level.inMilligramsPerDeciliter,
        )

        fun toRecord(r: Libre3HealthRecord): BloodGlucoseRecord = BloodGlucoseRecord(
            time = Instant.ofEpochMilli(r.timeMs),
            zoneOffset = ZoneOffset.ofTotalSeconds(r.zoneOffsetSeconds),
            metadata = Metadata.autoRecorded(Device(Device.TYPE_UNKNOWN), r.clientRecordId, r.version),
            level = BloodGlucose.milligramsPerDeciliter(r.glucoseMgdl),
            specimenSource = BloodGlucoseRecord.SPECIMEN_SOURCE_INTERSTITIAL_FLUID,
        )
    }
}
