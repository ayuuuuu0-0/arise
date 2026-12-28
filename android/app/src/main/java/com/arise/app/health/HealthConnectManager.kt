package com.arise.app.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class HealthConnectRunImport(
    val healthConnectId: String,
    val dateIso: String,
    val sessionType: String,
    val distanceKm: Float,
    val durationMinutes: Int,
    val paceMinPerKm: Float,
    val avgHeartRateBpm: Int?,
    val maxHeartRateBpm: Int?,
    val title: String
)

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

object HealthConnectManager {
    val REQUIRED_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class)
    )

    fun checkAvailability(context: Context): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context, "com.google.android.apps.healthdata")) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    suspend fun hasAllPermissions(context: Context): Boolean {
        if (checkAvailability(context) != HealthConnectAvailability.AVAILABLE) return false
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(REQUIRED_PERMISSIONS)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Reads recent Running & Walking sessions (last 14 days) synced to Health Connect
     * (including from Samsung Health!), joining distance, pace & heart rate metrics.
     */
    suspend fun fetchRecentRuns(context: Context, daysBack: Long = 14): Result<List<HealthConnectRunImport>> {
        if (checkAvailability(context) != HealthConnectAvailability.AVAILABLE) {
            return Result.failure(IllegalStateException("Health Connect is not installed or needs update on this device."))
        }
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val end = Instant.now()
            val start = end.minus(daysBack, ChronoUnit.DAYS)

            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, end)
                )
            )

            val validTypes = setOf(
                ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
                ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
                ExerciseSessionRecord.EXERCISE_TYPE_WALKING
            )

            val imports = mutableListOf<HealthConnectRunImport>()
            for (session in response.records) {
                if (session.exerciseType !in validTypes) continue
                val durationMin = Duration.between(session.startTime, session.endTime).toMinutes().toInt().coerceAtLeast(1)

                val agg = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(
                            DistanceRecord.DISTANCE_TOTAL,
                            HeartRateRecord.BPM_AVG,
                            HeartRateRecord.BPM_MAX
                        ),
                        timeRangeFilter = TimeRangeFilter.between(session.startTime, session.endTime)
                    )
                )
                val distMeters = agg[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0
                val distKm = (distMeters / 1000.0).toFloat()
                val avgHr = agg[HeartRateRecord.BPM_AVG]?.toInt()
                val maxHr = agg[HeartRateRecord.BPM_MAX]?.toInt()
                val pace = if (distKm > 0.05f) durationMin.toFloat() / distKm else 0f

                val sessionType = when {
                    session.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "walk"
                    distKm >= 4.5f -> "tempo_5k"
                    pace in 4.0f..7.5f -> "easy_run"
                    else -> "run_walk"
                }

                val dateIso = session.startTime.atZone(ZoneId.systemDefault()).toLocalDate().toString()
                imports.add(
                    HealthConnectRunImport(
                        healthConnectId = session.metadata.id,
                        dateIso = dateIso,
                        sessionType = sessionType,
                        distanceKm = if (distKm > 0f) distKm else 0f,
                        durationMinutes = durationMin,
                        paceMinPerKm = pace,
                        avgHeartRateBpm = avgHr,
                        maxHeartRateBpm = maxHr,
                        title = session.title ?: if (sessionType == "walk") "Samsung Health Walk" else "Samsung Health Run"
                    )
                )
            }
            Result.success(imports.sortedByDescending { it.dateIso })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
