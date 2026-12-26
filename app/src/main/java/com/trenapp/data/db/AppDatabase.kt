package com.trenapp.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.RoomDatabase.JournalMode
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises WHERE isArchived = 0 ORDER BY name")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observe(id: String): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun get(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE isArchived = 0")
    suspend fun getAll(): List<ExerciseEntity>

    @Query("SELECT COUNT(*) FROM exercises WHERE isCustom = 0")
    suspend fun builtInCount(): Int

    @Query("SELECT * FROM exercises")
    fun observeAllIncludingArchived(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<ExerciseEntity>

    @Upsert
    suspend fun upsertAll(items: List<ExerciseEntity>)
}

@Database(
    entities = [
        ExerciseEntity::class,
        ProgramEntity::class,
        ProgramDayEntity::class,
        ProgramExerciseEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class,
        BodyMetricEntity::class,
        BodyMeasureEntity::class,
        FoodEntity::class,
        RecipeIngredientEntity::class,
        MealEntryEntity::class,
        WaterEntryEntity::class,
        PlateauStepEntity::class,
        SyncRowEntity::class,
        SyncStateEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun programDao(): ProgramDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun bodyMetricDao(): BodyMetricDao
    abstract fun bodyMeasureDao(): BodyMeasureDao
    abstract fun foodDao(): FoodDao
    abstract fun diaryDao(): DiaryDao
    abstract fun plateauDao(): PlateauDao
    abstract fun syncDao(): SyncDao

    companion object {
        const val NAME = "trenapp.db"
        const val VERSION = 13

        /** 1 → 2: вода в напитках и в записях дневника. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN waterPer100 REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE meal_entries ADD COLUMN waterMl REAL NOT NULL DEFAULT 0")
            }
        }

        /** 2 → 3: предупреждения и отметка «прыжковое» у упражнений (кардио-интервалы). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN cautions TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN highImpact INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * 3 → 4: пауза и разминка у тренировки; фактический отдых, скорость, наклон
         * и уровень у подхода; штуки у записи питания. Только новые столбцы со значениями
         * по умолчанию: старые записи не меняются.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN pausedMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN pausedAt INTEGER")
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN warmupDone INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN restSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN speedKmh REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN incline REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN level REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE meal_entries ADD COLUMN portion TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * 4 → 5: отметка заминки у тренировки; у записей спортпита появились «какая добавка»
         * и «когда приняли».
         * Старые записи с тренировки хранили время приёма в конце названия
         * («…, до тренировки»): переносим его в отдельный столбец и убираем из названия.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN cooldownDone INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE meal_entries ADD COLUMN supplement TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE meal_entries ADD COLUMN timing TEXT NOT NULL DEFAULT ''")
                val supp = "mealType = 'SUPPLEMENTS'"
                listOf(", до тренировки" to "BEFORE", ", после тренировки" to "AFTER").forEach { (suffix, timing) ->
                    db.execSQL(
                        "UPDATE meal_entries SET timing = ?, name = substr(name, 1, length(name) - ?) " +
                            "WHERE $supp AND substr(name, -?) = ?",
                        arrayOf<Any>(timing, suffix.length, suffix.length, suffix),
                    )
                }
                com.trenapp.domain.Supplement.entries.forEach { s ->
                    // Записи с тренировки: название начинается с имени добавки («Креатин 5 г на воде 250 мл»).
                    db.execSQL(
                        "UPDATE meal_entries SET supplement = ? WHERE $supp AND foodId IS NULL AND supplement = '' " +
                            "AND (name = ? OR substr(name, 1, ?) = ?)",
                        arrayOf<Any>(s.name, s.title, s.title.length + 1, s.title + " "),
                    )
                }
                // Записи из базы продуктов: креатин, протеин на воде и так далее.
                listOf(
                    "PROTEIN" to listOf("whey", "whey_water", "whey_milk"),
                    "GAINER" to listOf("gainer_water"),
                    "CREATINE" to listOf("creatine"),
                    "BCAA" to listOf("bcaa"),
                    "PREWORKOUT" to listOf("preworkout"),
                    "ISOTONIC" to listOf("isotonic"),
                ).forEach { (kind, keys) ->
                    db.execSQL(
                        "UPDATE meal_entries SET supplement = ? WHERE $supp AND supplement = '' AND foodId IN " +
                            "(SELECT id FROM foods WHERE seedKey IN (${keys.joinToString { "'$it'" }}))",
                        arrayOf<Any>(kind),
                    )
                }
            }
        }

        /** Продукт из встроенной базы, у которого поправили КБЖУ: обновление базы его не перезапишет. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE foods ADD COLUMN isEdited INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 0.5: клетчатка в записях дневника и пульс в кардио. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meal_entries ADD COLUMN fiber REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN hrAvg INTEGER")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN hrMax INTEGER")
            }
        }

        /** 0.6: застой и разгрузки, тренировки в пост. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN fasting INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN deload INTEGER NOT NULL DEFAULT 0")
                db.execSQL(PLATEAU_TABLE)
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_plateau_steps_exerciseId` ON `plateau_steps` (`exerciseId`)")
            }
        }

        /** 0.7.2: упражнение сворачивается по кнопке «Завершить упражнение», а не само после последнего подхода. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_sessions ADD COLUMN closedExercises TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Учёт записей для синхронизации. Заполняет его и ставит триггеры [SyncSchema.install] при открытии базы. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) = SYNC_TABLES.forEach(db::execSQL)
        }

        /** Витамины и минералы у продуктов. Встроенные получают их при загрузке новой базы продуктов. */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(MICROS_COLUMN)
        }

        /** Замеры тела лентой. */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) = MEASURES_TABLE.forEach(db::execSQL)
        }

        /** Под что собрана программа: место, снаряжение, акцент. И где прошла тренировка. */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) = SETUP_COLUMNS.forEach(db::execSQL)
        }

        internal val SETUP_COLUMNS = listOf("place", "gear", "accent").map { "ALTER TABLE programs ADD COLUMN $it TEXT NOT NULL DEFAULT ''" } +
            listOf("home", "dumbbells").map { "ALTER TABLE workout_sessions ADD COLUMN $it INTEGER NOT NULL DEFAULT 0" }

        internal val MEASURES_TABLE = listOf(
            "CREATE TABLE IF NOT EXISTS `body_measures` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`waist` REAL, `hips` REAL, `chest` REAL, `arm` REAL, `thigh` REAL, `calf` REAL, `neck` REAL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_body_measures_epochDay` ON `body_measures` (`epochDay`)",
        )

        internal const val MICROS_COLUMN = "ALTER TABLE foods ADD COLUMN micros TEXT NOT NULL DEFAULT ''"

        internal val SYNC_TABLES = listOf(
            "CREATE TABLE IF NOT EXISTS `sync_rows` (`tbl` TEXT NOT NULL, `rowKey` TEXT NOT NULL, `uid` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, `syncedAt` INTEGER NOT NULL DEFAULT 0, `deleted` INTEGER NOT NULL DEFAULT 0, `part` TEXT NOT NULL DEFAULT '', " +
                "PRIMARY KEY(`tbl`, `rowKey`))",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_rows_tbl_uid` ON `sync_rows` (`tbl`, `uid`)",
            "CREATE INDEX IF NOT EXISTS `index_sync_rows_part` ON `sync_rows` (`part`)",
            "CREATE TABLE IF NOT EXISTS `sync_state` (`id` INTEGER NOT NULL, `applying` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
        )

        private const val PLATEAU_TABLE = "CREATE TABLE IF NOT EXISTS `plateau_steps` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `exerciseId` TEXT, `kind` TEXT NOT NULL, " +
            "`appliedAt` INTEGER NOT NULL, `untilAt` INTEGER, `closedAt` INTEGER, `sessionId` INTEGER, " +
            "`programExerciseId` INTEGER, `fromValue` TEXT NOT NULL, `toValue` TEXT NOT NULL, `weight` REAL)"

        /** @param name другое имя — для пробы: открывается ли файл резервной копии */
        fun create(context: Context, name: String = NAME): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) = SyncSchema.install(db)
                })
                // Без WAL вся база лежит в одном файле: так её целиком забирает резервная копия Android
                // и ручная копия в файл. Данных мало, скорость не страдает.
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}
