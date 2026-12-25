package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.IntervalMode

@Database(
    entities = [
        MeditationSession::class,
        MeditationPreset::class,
        PersonalQuote::class,
        RetreatPlan::class,
    ],
    version = 9,
    exportSchema = false,
)
abstract class StillnessDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun presetDao(): PresetDao
    abstract fun personalQuoteDao(): PersonalQuoteDao
    abstract fun retreatPlanDao(): RetreatPlanDao

    companion object {
        @Volatile
        private var INSTANCE: StillnessDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN start_bell_strikes INTEGER NOT NULL DEFAULT 1"
                )
                val cursor = db.query("SELECT COUNT(*) FROM presets WHERE duration_sec <= 0")
                val hasFreeSit = cursor.use { c -> c.moveToFirst() && c.getInt(0) > 0 }
                if (!hasFreeSit) {
                    db.execSQL(
                        """
                        INSERT INTO presets (
                            name, duration_sec, warmup_sec, start_bell, start_bell_strikes,
                            interval_mode, interval_sec, interval_bell, end_bell, end_bell_strikes, ambient_sound
                        ) VALUES (
                            'Free Sit', 0, 10, '${BellSound.TIBETAN_BOWL.id}', 1,
                            '${IntervalMode.OFF.id}', 600, '${BellSound.CHIME.id}',
                            '${BellSound.ZEN_GONG.id}', 3, '${AmbientSound.SILENCE.id}'
                        )
                        """.trimIndent()
                    )
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN bell_strike_interval_sec INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN auto_dnd INTEGER DEFAULT NULL"
                )
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN overtime_enabled INTEGER DEFAULT NULL"
                )
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN keep_screen_awake INTEGER DEFAULT NULL"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN stages_json TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE sessions ADD COLUMN tags TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    UPDATE presets
                    SET sort_order = (
                        SELECT COUNT(*) FROM presets AS p2 WHERE p2.id < presets.id
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN pre_end_bell_sec INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN breath_pacer_enabled INTEGER DEFAULT NULL"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS personal_quotes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        text TEXT NOT NULL,
                        source TEXT NOT NULL DEFAULT '',
                        is_favorite INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS retreat_plans (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        blocks_json TEXT NOT NULL DEFAULT '',
                        active_block_index INTEGER NOT NULL DEFAULT 0,
                        is_active INTEGER NOT NULL DEFAULT 0,
                        started_at INTEGER NOT NULL DEFAULT 0,
                        completed_blocks_mask INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE sessions ADD COLUMN local_date_iso TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE sessions ADD COLUMN utc_offset_minutes INTEGER DEFAULT NULL"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_sessions_local_date_iso ON sessions(local_date_iso)"
                )
                val tz = java.util.TimeZone.getDefault()
                val cal = java.util.Calendar.getInstance(tz)
                val cursor = db.query("SELECT id, start_timestamp FROM sessions")
                cursor.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val ts = c.getLong(1)
                        cal.timeInMillis = ts
                        val year = cal.get(java.util.Calendar.YEAR)
                        val month = cal.get(java.util.Calendar.MONTH) + 1
                        val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
                        val iso = "%04d-%02d-%02d".format(java.util.Locale.US, year, month, day)
                        val offsetMin = tz.getOffset(ts) / 60_000
                        db.execSQL(
                            "UPDATE sessions SET local_date_iso = ?, utc_offset_minutes = ? WHERE id = ?",
                            arrayOf<Any>(iso, offsetMin, id),
                        )
                    }
                }
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN cooldown_sec INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN opening_text TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN closing_text TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE sessions ADD COLUMN affect_tag TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE presets ADD COLUMN breath_cycle_count INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): StillnessDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StillnessDatabase::class.java,
                    "stillness.db",
                )
                    .setJournalMode(JournalMode.TRUNCATE)
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }

        val DEFAULT_PRESETS = listOf(
            MeditationPreset(
                name = "Morning Practice",
                durationSec = 20 * 60,
                warmupSec = 10,
                startBell = BellSound.TIBETAN_BOWL.id,
                startBellStrikes = 1,
                intervalMode = IntervalMode.OFF.id,
                intervalSec = 5 * 60,
                intervalBell = BellSound.CHIME.id,
                endBell = BellSound.ZEN_GONG.id,
                endBellStrikes = 3,
                ambientSound = AmbientSound.SILENCE.id,
                sortOrder = 0,
            ),
            MeditationPreset(
                name = "Open Session",
                durationSec = 0,
                warmupSec = 10,
                startBell = BellSound.TIBETAN_BOWL.id,
                startBellStrikes = 1,
                intervalMode = IntervalMode.OFF.id,
                intervalSec = 10 * 60,
                intervalBell = BellSound.CHIME.id,
                endBell = BellSound.ZEN_GONG.id,
                endBellStrikes = 3,
                ambientSound = AmbientSound.SILENCE.id,
                sortOrder = 1,
            ),
            MeditationPreset(
                name = "Quick Reset",
                durationSec = 5 * 60,
                warmupSec = 5,
                startBell = BellSound.TINGSHA.id,
                startBellStrikes = 1,
                intervalMode = IntervalMode.OFF.id,
                intervalSec = 5 * 60,
                intervalBell = BellSound.WOODBLOCK.id,
                endBell = BellSound.TINGSHA.id,
                endBellStrikes = 1,
                ambientSound = AmbientSound.SILENCE.id,
                sortOrder = 2,
            ),
            MeditationPreset(
                name = "Deep Session",
                durationSec = 45 * 60,
                warmupSec = 15,
                startBell = BellSound.TIBETAN_BOWL.id,
                startBellStrikes = 1,
                intervalMode = IntervalMode.FIXED.id,
                intervalSec = 15 * 60,
                intervalBell = BellSound.WOODBLOCK.id,
                endBell = BellSound.ZEN_GONG.id,
                endBellStrikes = 3,
                ambientSound = AmbientSound.RAIN.id,
                sortOrder = 3,
            ),
        )
    }
}
