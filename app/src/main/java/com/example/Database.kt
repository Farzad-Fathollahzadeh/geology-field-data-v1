package com.example

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

// --- ENTITIES ---

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val description: String?,
    val date: String,
    val utmZoneMode: String = "AUTO", // AUTO or MANUAL
    val utmZoneManual: String = "39N"
)

@Entity(
    tableName = "field_sites",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"]), androidx.room.Index(value = ["siteCode"])]
)
data class FieldSite(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Int = 1,
    val siteCode: String,                       // e.g. "FS-001" or "SITE-101"
    val siteName: String = "",                  // Human-readable locality/site name
    val latitude: Double = 0.0,                 // GPS Latitude
    val longitude: Double = 0.0,                // GPS Longitude
    val elevation: Double = 0.0,                // GPS Elevation in meters
    val accuracy: Double = 0.0,                 // GPS Horizontal accuracy in meters
    val utmEasting: Double? = null,             // UTM Easting coordinate
    val utmNorthing: Double? = null,            // UTM Northing coordinate
    val utmZone: String? = null,                // UTM Grid Zone designation (e.g., "39N")
    val description: String? = null,            // Field site notes/description
    val rockType: String? = null,               // Lithology / rock classification
    val geologistName: String? = null,          // Name/ID of observing geologist
    val photoPath: String? = null,              // Path to captured site image
    val timestamp: Long = System.currentTimeMillis(), // Field observation timestamp (ms)
    val createdAt: Long = System.currentTimeMillis(), // Database insertion timestamp (ms)
    val updatedAt: Long = System.currentTimeMillis()  // Last modified timestamp (ms)
)

@Entity(
    tableName = "stations",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"])]
)
data class Station(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val stationCode: String, // e.g. LITH-001
    val prefix: String,      // e.g. LITH
    val latitude: Double,
    val longitude: Double,
    val elevation: Double,
    val accuracy: Double,
    val elevationAccuracy: Double = 0.0,
    val utmEasting: Double,
    val utmNorthing: Double,
    val utmZone: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "observations",
    foreignKeys = [
        ForeignKey(
            entity = Station::class,
            parentColumns = ["id"],
            childColumns = ["stationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["stationId"])]
)
data class Observation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val stationId: Int = 0,
    val fieldSiteId: Long? = null,              // Optional link to FieldSite entity
    val observationType: String,                // Lithology, Alteration, Fault, Joint, Vein, Structure, Mineralization, Sample
    val photoPath: String? = null,
    val notes: String? = null,

    // GPS Coordinates
    val latitude: Double = 0.0,                 // GPS Latitude
    val longitude: Double = 0.0,                // GPS Longitude
    val elevation: Double = 0.0,                // GPS Elevation in meters
    val accuracy: Double = 0.0,                 // GPS Accuracy in meters

    // Timestamps
    val timestamp: Long = System.currentTimeMillis(), // Field observation timestamp (ms)
    val createdAt: Long = System.currentTimeMillis(), // Record creation timestamp (ms)
    val updatedAt: Long = System.currentTimeMillis(), // Record modification timestamp (ms)

    // Lithology-specific fields
    val lithologyType: String? = null,
    val texture: String? = null,
    val color: String? = null,
    val grainSize: String? = null,
    val lithologyAlteration: String? = null,
    val lithologyMineralization: String? = null,

    // Alteration-specific fields
    val alterationType: String? = null,
    val intensity: String? = null,
    val hostRock: String? = null,
    val associatedMinerals: String? = null,

    // Fault-specific fields
    val faultType: String? = null,
    val strike: Int? = null,
    val dip: Int? = null,
    val dipDirection: Int? = null,
    val rake: Int? = null,
    val rakeDirection: String? = null,
    val movement: String? = null,
    val width: Double? = null, // Width in cm/meters

    // Joint-specific fields
    val jointType: String? = null,
    val jointSpacing: Double? = null,

    // Vein-specific fields
    val veinType: String? = null,
    val veinMineralogy: String? = null,

    // Structure-specific fields
    val structureType: String? = null,

    // Mineralization-specific fields
    val minStyle: String? = null,
    val minAssociatedMinerals: String? = null,
    val minGradeEstimate: String? = null
)

@Entity(
    tableName = "samples",
    foreignKeys = [
        ForeignKey(
            entity = Observation::class,
            parentColumns = ["id"],
            childColumns = ["observationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["observationId"])]
)
data class Sample(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val observationId: Int = 0,
    val fieldSiteId: Long? = null,              // Optional link to FieldSite entity
    val sampleCodeId: String,                   // e.g. DZ-014-A
    val sampleType: String,                     // Hand specimen, Core, Soil, Stream sediment, etc.
    val description: String? = null,
    val photoPath: String? = null,

    // GPS Coordinates
    val latitude: Double = 0.0,                 // GPS Latitude
    val longitude: Double = 0.0,                // GPS Longitude
    val elevation: Double = 0.0,                // GPS Elevation in meters
    val accuracy: Double = 0.0,                 // GPS Accuracy in meters

    // Timestamps
    val timestamp: Long = System.currentTimeMillis(), // Sample collection timestamp (ms)
    val createdAt: Long = System.currentTimeMillis(), // Record creation timestamp (ms)
    val updatedAt: Long = System.currentTimeMillis(), // Record modification timestamp (ms)

    // Additional sample attributes
    val weightKg: Double? = null,               // Sample weight in kilograms
    val storageLocation: String? = null,        // Storage / core box location
    val assayStatus: String? = "Pending"        // Assay laboratory status
)

@Entity(
    tableName = "tracks",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"])]
)
data class Track(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int = 1,
    val name: String,
    val pointsJson: String, // format: "[[lat,lon,ele,time,accuracy,heading],...]"
    val lengthMeters: Double = 0.0,
    val durationSeconds: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val colorHex: String = "#ff3d00",
    val strokeWidth: Float = 4.5f
)

data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val ele: Double,
    val time: Long,
    val accuracy: Double,
    val heading: Double
)

fun parsePointsJson(json: String): List<TrackPoint> {
    if (json.length <= 2) return emptyList()
    return try {
        val len = json.length
        val result = ArrayList<TrackPoint>(maxOf(16, len / 42))
        var i = 0
        while (i < len) {
            val start = json.indexOf('[', i)
            if (start < 0) break
            // Skip outer '[' if immediately followed by '['
            if (start + 1 < len && json[start + 1] == '[') {
                i = start + 1
                continue
            }
            val end = json.indexOf(']', start + 1)
            if (end < 0) break
            if (end > start + 1) {
                val segment = json.substring(start + 1, end)
                val parts = segment.split(',')
                if (parts.size >= 2) {
                    val lat = parts[0].trim().toDoubleOrNull() ?: 0.0
                    val lon = parts[1].trim().toDoubleOrNull() ?: 0.0
                    val ele = parts.getOrNull(2)?.trim()?.toDoubleOrNull() ?: 0.0
                    val time = parts.getOrNull(3)?.trim()?.toLongOrNull() ?: 0L
                    val hasAccuracy = parts.size >= 6
                    val accuracy = if (hasAccuracy) (parts.getOrNull(4)?.trim()?.toDoubleOrNull() ?: 1.0) else 5.0
                    val heading = if (hasAccuracy) {
                        parts.getOrNull(5)?.trim()?.toDoubleOrNull() ?: 0.0
                    } else {
                        parts.getOrNull(4)?.trim()?.toDoubleOrNull() ?: 0.0
                    }
                    result.add(TrackPoint(lat, lon, ele, time, accuracy, heading))
                }
            }
            i = end + 1
        }
        result
    } catch (_: Exception) {
        emptyList()
    }
}

fun serializeTrackPoints(points: List<TrackPoint>): String {
    if (points.isEmpty()) return "[]"
    val sb = StringBuilder(points.size * 52 + 2)
    sb.append('[')
    for (idx in points.indices) {
        if (idx > 0) sb.append(',')
        val p = points[idx]
        sb.append('[')
            .append(p.lat).append(',')
            .append(p.lon).append(',')
            .append(p.ele).append(',')
            .append(p.time).append(',')
            .append(p.accuracy).append(',')
            .append(p.heading).append(']')
    }
    sb.append(']')
    return sb.toString()
}

@Entity(
    tableName = "boreholes",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"])]
)
data class Borehole(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val boreholeCode: String,
    val latitude: Double,
    val longitude: Double,
    val elevation: Double,
    val azimuth: Double,
    val dip: Double,
    val plannedDepth: Double = 50.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "borehole_daily_reports",
    foreignKeys = [
        ForeignKey(
            entity = Borehole::class,
            parentColumns = ["id"],
            childColumns = ["boreholeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["boreholeId"])]
)
data class BoreholeDailyReport(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val boreholeId: Int,
    val reportDate: String,
    val shift: String, // Day, Night
    val progressMeters: Double,
    val stoppagesHours: Double,
    val problemsRemarks: String,
    val shiftGeologist: String = "",
    val drillRigId: String = ""
)

@Entity(
    tableName = "borehole_core_runs",
    foreignKeys = [
        ForeignKey(
            entity = Borehole::class,
            parentColumns = ["id"],
            childColumns = ["boreholeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["boreholeId"])]
)
data class BoreholeCoreRun(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val boreholeId: Int,
    val runNumber: Int,
    val depthFrom: Double,
    val depthTo: Double,
    val recoveryPercent: Double,
    val rqdPercent: Double,
    val lithology: String,
    val mineralization: String,
    val alteration: String,
    val fractureFrequency: Int,
    val ucsMpa: Double,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rock_mechanics_evaluations",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"])]
)
data class RockMechanicsEvaluation(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val locationName: String,
    val evaluationType: String, // RMR, Hoek-Brown, MRMR, RMi
    val evaluationDate: String,
    
    // RMR fields
    val rmrUcsVal: Double = 0.0,
    val rmrRqdVal: Double = 0.0,
    val rmrSpacingVal: Double = 0.0,
    val rmrConditionVal: Double = 0.0,
    val rmrWaterVal: Double = 0.0,
    val rmrAdjustmentVal: Double = 0.0,
    val rmrScore: Double = 0.0,
    val rmrClass: String = "",
    
    // Hoek-Brown fields
    val hbSigci: Double = 0.0,
    val hbGsi: Double = 0.0,
    val hbMi: Double = 0.0,
    val hbD: Double = 0.0,
    val hbMb: Double = 0.0,
    val hbS: Double = 0.0,
    val hbA: Double = 0.0,
    val hbSigmaci: Double = 0.0,
    
    // MRMR fields
    val mrmrRmrBasic: Double = 0.0,
    val mrmrWeatheringAdj: Double = 0.0,
    val mrmrJointOrientationAdj: Double = 0.0,
    val mrmrDrillingAdj: Double = 0.0,
    val mrmrScore: Double = 0.0,
    val mrmrClass: String = "",
    
    // RMi fields
    val rmiUcs: Double = 0.0,
    val rmiJp: Double = 0.0,
    val rmiValue: Double = 0.0,
    
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "geological_contacts",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"])]
)
data class GeologicalContactEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val projectId: Int,
    val name: String,
    val type: String, // "FORMATION_CONTACT", "FAULT_CONTACT", "GRADATIONAL_CONTACT"
    val colorHex: String,
    val pointsJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_picklists",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"])]
)
data class ProjectPicklistEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val category: String, // "LITHOLOGY", "FORMATION", "ALTERATION", "MINERALIZATION"
    val label: String,
    val code: String = "",
    val colorHex: String = "#0D47A1",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "compass_logs")
data class CompassLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int? = null,
    val stationId: Int? = null,
    val stationCode: String? = null,
    val azimuth: Float,
    val dipAngle: Float,
    val dipDirection: Float,
    val strikeRHR: Float,
    val structureType: String,
    val formation: String,
    val declination: Float = 0f,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "soil_grid_samples",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [androidx.room.Index(value = ["projectId"])]
)
data class SoilGridSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val gridName: String,
    val sampleCode: String,
    val rowLabel: String,
    val colIndex: Int,
    val latitude: Double,
    val longitude: Double,
    val elevation: Double = 0.0,
    val utmEasting: Double = 0.0,
    val utmNorthing: Double = 0.0,
    val utmZone: String = "",
    val status: String = "PLANNED", // PLANNED, COLLECTED, SENT_TO_LAB, ASSAYED
    val horizon: String = "B-Horizon",
    val soilColor: String = "",
    val moisture: String = "Dry",
    val weightKg: Double = 0.0,
    val assayAuPpm: Double? = null,
    val assayCuPpm: Double? = null,
    val notes: String = "",
    val collectedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)


// --- DAO ---

@Dao
interface GeologyDao {
    
    // Projects
    @Query("SELECT * FROM projects ORDER BY id DESC")
    fun getAllProjects(): Flow<List<Project>>

    @Query("SELECT * FROM stations")
    fun getAllStations(): Flow<List<Station>>

    @Query("SELECT * FROM observations")
    fun getAllObservations(): Flow<List<Observation>>

    @Query("SELECT * FROM samples")
    fun getAllSamples(): Flow<List<Sample>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun getProjectById(id: Int): Flow<Project?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: Project): Long

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: Int)

    // Stations
    @Query("SELECT * FROM stations WHERE projectId = :projectId ORDER BY id ASC")
    fun getStationsForProject(projectId: Int): Flow<List<Station>>

    @Query("SELECT * FROM stations WHERE id = :stationId")
    fun getStationById(stationId: Int): Flow<Station?>

    @Query("SELECT * FROM stations WHERE id = :stationId")
    suspend fun getStationByIdOnce(stationId: Int): Station?

    @Query("SELECT COUNT(*) FROM stations WHERE projectId = :projectId AND prefix = :prefix")
    suspend fun getStationCountForPrefix(projectId: Int, prefix: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStation(station: Station): Long

    @Query("DELETE FROM stations WHERE id = :id")
    suspend fun deleteStationById(id: Int)

    // Observations
    @Query("SELECT * FROM observations WHERE stationId = :stationId ORDER BY id DESC")
    fun getObservationsForStation(stationId: Int): Flow<List<Observation>>

    @Query("SELECT * FROM observations WHERE id = :observationId")
    suspend fun getObservationById(observationId: Int): Observation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObservation(observation: Observation): Long

    @Query("DELETE FROM observations WHERE id = :id")
    suspend fun deleteObservationById(id: Int)

    // Samples
    @Query("SELECT * FROM samples WHERE observationId = :observationId LIMIT 1")
    fun getSampleForObservation(observationId: Int): Flow<Sample?>

    @Query("SELECT * FROM samples WHERE observationId = :observationId LIMIT 1")
    suspend fun getSampleForObservationSync(observationId: Int): Sample?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSample(sample: Sample): Long

    @Query("SELECT * FROM samples WHERE observationId IN (SELECT id FROM observations WHERE stationId = :stationId)")
    fun getSamplesForStation(stationId: Int): Flow<List<Sample>>

    // Export query bindings (Sync flows/lists of everything for a Project)
    @Query("SELECT * FROM stations WHERE projectId = :projectId ORDER BY id ASC")
    suspend fun getStationsForProjectSync(projectId: Int): List<Station>

    @Query("SELECT * FROM observations WHERE stationId IN (SELECT id FROM stations WHERE projectId = :projectId) ORDER BY id ASC")
    suspend fun getObservationsForProjectSync(projectId: Int): List<Observation>

    @Query("SELECT * FROM samples WHERE observationId IN (SELECT id FROM observations WHERE stationId IN (SELECT id FROM stations WHERE projectId = :projectId)) ORDER BY id ASC")
    suspend fun getSamplesForProjectSync(projectId: Int): List<Sample>

    // Tracks
    @Query("SELECT * FROM tracks ORDER BY id DESC")
    fun getAllTracks(): Flow<List<Track>>

    @Query("SELECT * FROM tracks WHERE projectId = :projectId ORDER BY id DESC")
    fun getTracksForProject(projectId: Int): Flow<List<Track>>

    @Query("SELECT * FROM tracks WHERE projectId = :projectId ORDER BY id DESC")
    suspend fun getTracksForProjectSync(projectId: Int): List<Track>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: Track): Long

    @Query("UPDATE tracks SET name = :name WHERE id = :id")
    suspend fun updateTrackName(id: Int, name: String)

    @Query("UPDATE tracks SET name = :name, colorHex = :colorHex, strokeWidth = :strokeWidth WHERE id = :id")
    suspend fun updateTrackStyling(id: Int, name: String, colorHex: String, strokeWidth: Float)

    @Query("UPDATE tracks SET pointsJson = :pointsJson WHERE id = :id")
    suspend fun updateTrackPoints(id: Int, pointsJson: String)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteTrackById(id: Int)

    // Boreholes
    @Query("SELECT * FROM boreholes WHERE projectId = :projectId ORDER BY id ASC")
    fun getBoreholesForProject(projectId: Int): Flow<List<Borehole>>

    @Query("SELECT * FROM boreholes WHERE id = :id")
    fun getBoreholeById(id: Int): Flow<Borehole?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBorehole(borehole: Borehole): Long

    @Query("DELETE FROM boreholes WHERE id = :id")
    suspend fun deleteBoreholeById(id: Int)

    // Borehole Daily Reports
    @Query("SELECT * FROM borehole_daily_reports WHERE boreholeId = :boreholeId ORDER BY id DESC")
    fun getDailyReportsForBorehole(boreholeId: Int): Flow<List<BoreholeDailyReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyReport(report: BoreholeDailyReport): Long

    @Query("DELETE FROM borehole_daily_reports WHERE id = :id")
    suspend fun deleteDailyReportById(id: Int)

    // Borehole Core Runs
    @Query("SELECT * FROM borehole_core_runs WHERE boreholeId = :boreholeId ORDER BY runNumber ASC")
    fun getCoreRunsForBorehole(boreholeId: Int): Flow<List<BoreholeCoreRun>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoreRun(coreRun: BoreholeCoreRun): Long

    @Query("DELETE FROM borehole_core_runs WHERE id = :id")
    suspend fun deleteCoreRunById(id: Int)

    @Query("SELECT * FROM boreholes WHERE projectId = :projectId ORDER BY id ASC")
    suspend fun getBoreholesForProjectSync(projectId: Int): List<Borehole>

    @Query("SELECT * FROM borehole_daily_reports WHERE boreholeId = :boreholeId ORDER BY id DESC")
    suspend fun getDailyReportsForBoreholeSync(boreholeId: Int): List<BoreholeDailyReport>

    @Query("SELECT * FROM borehole_core_runs WHERE boreholeId = :boreholeId ORDER BY runNumber ASC")
    suspend fun getCoreRunsForBoreholeSync(boreholeId: Int): List<BoreholeCoreRun>

    // Rock Mechanics Evaluations
    @Query("SELECT * FROM rock_mechanics_evaluations WHERE projectId = :projectId ORDER BY id DESC")
    fun getRockMechanicsEvaluationsForProject(projectId: Int): Flow<List<RockMechanicsEvaluation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRockMechanicsEvaluation(evaluation: RockMechanicsEvaluation): Long

    @Query("DELETE FROM rock_mechanics_evaluations WHERE id = :id")
    suspend fun deleteRockMechanicsEvaluationById(id: Int)

    // Field Sites
    @Query("SELECT * FROM field_sites ORDER BY timestamp DESC")
    fun getAllFieldSites(): Flow<List<FieldSite>>

    @Query("SELECT * FROM field_sites WHERE projectId = :projectId ORDER BY timestamp DESC")
    fun getFieldSitesForProject(projectId: Int): Flow<List<FieldSite>>

    @Query("SELECT * FROM field_sites WHERE id = :fieldSiteId")
    fun getFieldSiteById(fieldSiteId: Long): Flow<FieldSite?>

    @Query("SELECT * FROM field_sites WHERE id = :fieldSiteId")
    suspend fun getFieldSiteByIdOnce(fieldSiteId: Long): FieldSite?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFieldSite(fieldSite: FieldSite): Long

    @Query("DELETE FROM field_sites WHERE id = :id")
    suspend fun deleteFieldSiteById(id: Long)

    // Geological Contacts / Boundaries
    @Query("SELECT * FROM geological_contacts ORDER BY createdAt DESC")
    fun getAllContacts(): Flow<List<GeologicalContactEntity>>

    @Query("SELECT * FROM geological_contacts WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun getContactsForProject(projectId: Int): Flow<List<GeologicalContactEntity>>

    @Query("SELECT * FROM geological_contacts WHERE projectId = :projectId ORDER BY createdAt DESC")
    suspend fun getContactsForProjectSync(projectId: Int): List<GeologicalContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: GeologicalContactEntity)

    @Query("DELETE FROM geological_contacts WHERE id = :id")
    suspend fun deleteContactById(id: String)

    // Observation / Sample photo updates (for annotated outcrop sketches)
    @Query("UPDATE observations SET photoPath = :photoPath, updatedAt = :updatedAt WHERE id = :obsId")
    suspend fun updateObservationPhotoPath(obsId: Int, photoPath: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE samples SET photoPath = :photoPath, updatedAt = :updatedAt WHERE id = :sampleId")
    suspend fun updateSamplePhotoPath(sampleId: Int, photoPath: String?, updatedAt: Long = System.currentTimeMillis())

    // Controlled Project Picklists (Lithology / Formation / Alteration / Mineralization)
    @Query("SELECT * FROM project_picklists ORDER BY category ASC, label ASC")
    fun getAllPicklists(): Flow<List<ProjectPicklistEntity>>

    @Query("SELECT * FROM project_picklists WHERE projectId = :projectId ORDER BY category ASC, label ASC")
    fun getPicklistsForProject(projectId: Int): Flow<List<ProjectPicklistEntity>>

    @Query("SELECT * FROM project_picklists WHERE projectId = :projectId ORDER BY category ASC, label ASC")
    suspend fun getPicklistsForProjectSync(projectId: Int): List<ProjectPicklistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPicklistItem(item: ProjectPicklistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPicklistItems(items: List<ProjectPicklistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObservations(items: List<Observation>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoreRuns(items: List<BoreholeCoreRun>)

    @Query("DELETE FROM project_picklists WHERE id = :id")
    suspend fun deletePicklistItemById(id: Int)

    // Field Compass Structural Logs
    @Query("SELECT * FROM compass_logs ORDER BY timestamp DESC")
    fun getCompassLogs(): Flow<List<CompassLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompassLog(log: CompassLogEntity): Long

    @Query("DELETE FROM compass_logs WHERE id = :id")
    suspend fun deleteCompassLogById(id: Int)

    @Query("DELETE FROM compass_logs")
    suspend fun clearCompassLogs()

    // Systematic Geochem Soil Sampling Grids
    @Query("SELECT * FROM soil_grid_samples ORDER BY gridName ASC, rowLabel ASC, colIndex ASC")
    fun getAllSoilGridSamples(): Flow<List<SoilGridSampleEntity>>

    @Query("SELECT * FROM soil_grid_samples WHERE projectId = :projectId ORDER BY gridName ASC, rowLabel ASC, colIndex ASC")
    fun getSoilGridSamplesForProject(projectId: Int): Flow<List<SoilGridSampleEntity>>

    @Query("SELECT * FROM soil_grid_samples WHERE projectId = :projectId ORDER BY gridName ASC, rowLabel ASC, colIndex ASC")
    suspend fun getSoilGridSamplesForProjectSync(projectId: Int): List<SoilGridSampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSoilGridSample(item: SoilGridSampleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSoilGridSamples(items: List<SoilGridSampleEntity>)

    @Query("DELETE FROM soil_grid_samples WHERE id = :id")
    suspend fun deleteSoilGridSampleById(id: Int)

    @Query("DELETE FROM soil_grid_samples WHERE projectId = :projectId AND gridName = :gridName")
    suspend fun deleteSoilGridByName(projectId: Int, gridName: String)
}


// --- DATABASE ---

@Database(
    entities = [
        Project::class, 
        Station::class, 
        Observation::class, 
        Sample::class, 
        Track::class,
        Borehole::class,
        BoreholeDailyReport::class,
        BoreholeCoreRun::class,
        RockMechanicsEvaluation::class,
        FieldSite::class,
        GeologicalContactEntity::class,
        ProjectPicklistEntity::class,
        CompassLogEntity::class,
        SoilGridSampleEntity::class
    ],
    version = 14,
    exportSchema = false
)
abstract class GeologyDatabase : RoomDatabase() {
    abstract fun dao(): GeologyDao

    companion object {
        @Volatile
        private var INSTANCE: GeologyDatabase? = null

        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `geological_contacts` (" +
                        "`id` TEXT NOT NULL, " +
                        "`projectId` INTEGER NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`colorHex` TEXT NOT NULL, " +
                        "`pointsJson` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE" +
                    ")"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_geological_contacts_projectId` ON `geological_contacts` (`projectId`)")
            }
        }

        val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `project_picklists` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`projectId` INTEGER NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`label` TEXT NOT NULL, " +
                        "`code` TEXT NOT NULL, " +
                        "`colorHex` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE" +
                    ")"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_picklists_projectId` ON `project_picklists` (`projectId`)")
            }
        }

        val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `compass_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`projectId` INTEGER, " +
                        "`stationId` INTEGER, " +
                        "`stationCode` TEXT, " +
                        "`azimuth` REAL NOT NULL, " +
                        "`dipAngle` REAL NOT NULL, " +
                        "`dipDirection` REAL NOT NULL, " +
                        "`strikeRHR` REAL NOT NULL, " +
                        "`structureType` TEXT NOT NULL, " +
                        "`formation` TEXT NOT NULL, " +
                        "`declination` REAL NOT NULL, " +
                        "`notes` TEXT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL" +
                    ")"
                )
            }
        }

        val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `soil_grid_samples` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`projectId` INTEGER NOT NULL, " +
                        "`gridName` TEXT NOT NULL, " +
                        "`sampleCode` TEXT NOT NULL, " +
                        "`rowLabel` TEXT NOT NULL, " +
                        "`colIndex` INTEGER NOT NULL, " +
                        "`latitude` REAL NOT NULL, " +
                        "`longitude` REAL NOT NULL, " +
                        "`elevation` REAL NOT NULL, " +
                        "`utmEasting` REAL NOT NULL, " +
                        "`utmNorthing` REAL NOT NULL, " +
                        "`utmZone` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`horizon` TEXT NOT NULL, " +
                        "`soilColor` TEXT NOT NULL, " +
                        "`moisture` TEXT NOT NULL, " +
                        "`weightKg` REAL NOT NULL, " +
                        "`assayAuPpm` REAL, " +
                        "`assayCuPpm` REAL, " +
                        "`notes` TEXT NOT NULL, " +
                        "`collectedAt` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE" +
                    ")"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_soil_grid_samples_projectId` ON `soil_grid_samples` (`projectId`)")
            }
        }

        fun getInstance(context: android.content.Context): GeologyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: androidx.room.Room.databaseBuilder(
                    context.applicationContext,
                    GeologyDatabase::class.java,
                    "geology_db"
                )
                .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        super.onOpen(db)
                        try {
                            db.execSQL("PRAGMA synchronous = NORMAL")
                            db.execSQL("PRAGMA temp_store = MEMORY")
                            db.execSQL("PRAGMA cache_size = -8000")
                        } catch (_: Exception) {}
                    }
                })
                .addMigrations(MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14)
                .fallbackToDestructiveMigration()
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
                .also { INSTANCE = it }
            }
        }
    }
}
