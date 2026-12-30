package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val durationMinutes: Int,
    val caloriesBurned: Int?,
    val completed: Boolean,
    val dateKey: String,
    val notes: String,
    val updatedAtMs: Long,
    val sets: Int? = null,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val distanceKm: Double? = null,
    val avgPaceSecPerKm: Int? = null,
) {
    fun toDomain() = WorkoutItem(
        id = id,
        title = title,
        category = WorkoutCategory.fromRaw(category),
        durationMinutes = durationMinutes,
        caloriesBurned = caloriesBurned,
        completed = completed,
        dateKey = dateKey,
        notes = notes,
        sets = sets,
        reps = reps,
        weightKg = weightKg,
        distanceKm = distanceKm,
        avgPaceSecPerKm = avgPaceSecPerKm,
        updatedAtMs = updatedAtMs,
    )
}

fun WorkoutItem.toEntity() = WorkoutEntity(
    id = id,
    title = title,
    category = category.name,
    durationMinutes = durationMinutes,
    caloriesBurned = caloriesBurned,
    completed = completed,
    dateKey = dateKey,
    notes = notes,
    updatedAtMs = updatedAtMs,
    sets = sets,
    reps = reps,
    weightKg = weightKg,
    distanceKm = distanceKm,
    avgPaceSecPerKm = avgPaceSecPerKm,
)

@Entity(tableName = "meals")
data class MealEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mealType: String,
    val calories: Int?,
    val proteinGrams: Int?,
    val carbsGrams: Int?,
    val fatGrams: Int?,
    val dateKey: String,
    val updatedAtMs: Long,
) {
    fun toDomain() = MealItem(
        id = id,
        name = name,
        mealType = MealType.fromRaw(mealType),
        calories = calories,
        proteinGrams = proteinGrams,
        carbsGrams = carbsGrams,
        fatGrams = fatGrams,
        dateKey = dateKey,
        updatedAtMs = updatedAtMs,
    )
}

fun MealItem.toEntity() = MealEntity(
    id = id,
    name = name,
    mealType = mealType.name,
    calories = calories,
    proteinGrams = proteinGrams,
    carbsGrams = carbsGrams,
    fatGrams = fatGrams,
    dateKey = dateKey,
    updatedAtMs = updatedAtMs,
)

@Entity(tableName = "weights")
data class WeightEntity(
    @PrimaryKey val id: String,
    val weightKg: Double,
    val dateKey: String,
    val note: String,
    val updatedAtMs: Long,
    val bodyFatPercent: Double? = null,
) {
    fun toDomain() = WeightItem(
        id = id,
        weightKg = weightKg,
        dateKey = dateKey,
        note = note,
        bodyFatPercent = bodyFatPercent,
        updatedAtMs = updatedAtMs,
    )
}

fun WeightItem.toEntity() = WeightEntity(
    id = id,
    weightKg = weightKg,
    dateKey = dateKey,
    note = note,
    updatedAtMs = updatedAtMs,
    bodyFatPercent = bodyFatPercent,
)

@Entity(tableName = "daily_ratings")
data class DailyRatingEntity(
    @PrimaryKey val dateKey: String,
    val score: Int,
    val tagsCsv: String,
    val note: String,
    val updatedAtMs: Long,
) {
    fun toDomain() = DailyRatingItem(
        dateKey = dateKey,
        score = score,
        tags = if (tagsCsv.isBlank()) emptyList() else tagsCsv.split("|").filter { it.isNotBlank() },
        note = note,
        updatedAtMs = updatedAtMs,
    )
}

fun DailyRatingItem.toEntity() = DailyRatingEntity(
    dateKey = dateKey,
    score = score,
    tagsCsv = tags.joinToString("|"),
    note = note,
    updatedAtMs = updatedAtMs,
)

@Entity(tableName = "assistant_messages")
data class AssistantMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val text: String,
    val createdAtMs: Long,
    val isError: Boolean = false,
    val citationsJson: String = "",
    val diagnosticDetail: String? = null,
    val undoActionId: String? = null,
    val undoLabel: String? = null,
)

@Entity(tableName = "assistant_audit_logs")
data class AssistantAuditEntity(
    @PrimaryKey val id: String,
    val toolName: String,
    val scope: String,
    val status: String,
    val summary: String,
    val timestampMs: Long,
)

@Dao
interface FitnessDao {
    @Query("SELECT * FROM workouts ORDER BY dateKey DESC, updatedAtMs DESC")
    fun observeAllWorkouts(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts")
    suspend fun getAllWorkoutsOnce(): List<WorkoutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkout(entity: WorkoutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkouts(entities: List<WorkoutEntity>)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: String)

    @Query("DELETE FROM workouts")
    suspend fun clearWorkouts()

    @Query("SELECT * FROM meals ORDER BY dateKey DESC, updatedAtMs DESC")
    fun observeAllMeals(): Flow<List<MealEntity>>

    @Query("SELECT * FROM meals")
    suspend fun getAllMealsOnce(): List<MealEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeal(entity: MealEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeals(entities: List<MealEntity>)

    @Query("DELETE FROM meals WHERE id = :id")
    suspend fun deleteMeal(id: String)

    @Query("DELETE FROM meals")
    suspend fun clearMeals()

    @Query("SELECT * FROM weights ORDER BY dateKey DESC, updatedAtMs DESC")
    fun observeAllWeights(): Flow<List<WeightEntity>>

    @Query("SELECT * FROM weights")
    suspend fun getAllWeightsOnce(): List<WeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeight(entity: WeightEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeights(entities: List<WeightEntity>)

    @Query("DELETE FROM weights WHERE id = :id")
    suspend fun deleteWeight(id: String)

    @Query("DELETE FROM weights")
    suspend fun clearWeights()

    @Query("SELECT * FROM daily_ratings ORDER BY dateKey DESC")
    fun observeAllRatings(): Flow<List<DailyRatingEntity>>

    @Query("SELECT * FROM daily_ratings")
    suspend fun getAllRatingsOnce(): List<DailyRatingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRating(entity: DailyRatingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRatings(entities: List<DailyRatingEntity>)

    @Query("DELETE FROM daily_ratings")
    suspend fun clearRatings()

    // --- Assistant persistence ---
    @Query("SELECT * FROM assistant_messages ORDER BY createdAtMs ASC")
    fun observeAssistantMessages(): Flow<List<AssistantMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssistantMessage(entity: AssistantMessageEntity)

    @Query("DELETE FROM assistant_messages")
    suspend fun clearAssistantMessages()

    @Query("SELECT * FROM assistant_audit_logs ORDER BY timestampMs DESC LIMIT 120")
    fun observeAuditLogs(): Flow<List<AssistantAuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(entity: AssistantAuditEntity)

    @Query("DELETE FROM assistant_audit_logs")
    suspend fun clearAuditLogs()
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workouts ADD COLUMN sets INTEGER")
        db.execSQL("ALTER TABLE workouts ADD COLUMN reps INTEGER")
        db.execSQL("ALTER TABLE workouts ADD COLUMN weightKg REAL")
        db.execSQL("ALTER TABLE workouts ADD COLUMN distanceKm REAL")
        db.execSQL("ALTER TABLE workouts ADD COLUMN avgPaceSecPerKm INTEGER")
        db.execSQL("ALTER TABLE weights ADD COLUMN bodyFatPercent REAL")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS assistant_messages (
                id TEXT NOT NULL PRIMARY KEY,
                role TEXT NOT NULL,
                text TEXT NOT NULL,
                createdAtMs INTEGER NOT NULL,
                isError INTEGER NOT NULL,
                citationsJson TEXT NOT NULL,
                diagnosticDetail TEXT,
                undoActionId TEXT,
                undoLabel TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS assistant_audit_logs (
                id TEXT NOT NULL PRIMARY KEY,
                toolName TEXT NOT NULL,
                scope TEXT NOT NULL,
                status TEXT NOT NULL,
                summary TEXT NOT NULL,
                timestampMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS workouts_new (
                id TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                durationMinutes INTEGER NOT NULL,
                caloriesBurned INTEGER,
                completed INTEGER NOT NULL,
                dateKey TEXT NOT NULL,
                notes TEXT NOT NULL,
                updatedAtMs INTEGER NOT NULL,
                sets INTEGER,
                reps INTEGER,
                weightKg REAL,
                distanceKm REAL,
                avgPaceSecPerKm INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO workouts_new (id, title, category, durationMinutes, caloriesBurned, completed, dateKey, notes, updatedAtMs, sets, reps, weightKg, distanceKm, avgPaceSecPerKm)
            SELECT id, title, category, durationMinutes, caloriesBurned, completed, dateKey, notes, updatedAtMs, sets, reps, weightKg, distanceKm, avgPaceSecPerKm FROM workouts
            """.trimIndent()
        )
        db.execSQL("DROP TABLE workouts")
        db.execSQL("ALTER TABLE workouts_new RENAME TO workouts")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS meals_new (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                mealType TEXT NOT NULL,
                calories INTEGER,
                proteinGrams INTEGER,
                carbsGrams INTEGER,
                fatGrams INTEGER,
                dateKey TEXT NOT NULL,
                updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO meals_new (id, name, mealType, calories, proteinGrams, carbsGrams, fatGrams, dateKey, updatedAtMs)
            SELECT id, name, mealType, calories, proteinGrams, carbsGrams, fatGrams, dateKey, updatedAtMs FROM meals
            """.trimIndent()
        )
        db.execSQL("DROP TABLE meals")
        db.execSQL("ALTER TABLE meals_new RENAME TO meals")
    }
}

@Database(
    entities = [
        WorkoutEntity::class,
        MealEntity::class,
        WeightEntity::class,
        DailyRatingEntity::class,
        AssistantMessageEntity::class,
        AssistantAuditEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class IronPulseDatabase : RoomDatabase() {
    abstract fun fitnessDao(): FitnessDao

    companion object {
        @Volatile
        private var INSTANCE: IronPulseDatabase? = null

        fun getInstance(context: Context): IronPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IronPulseDatabase::class.java,
                    "ironpulse.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object SeedDataFactory {
    fun sampleWorkouts(): List<WorkoutEntity> {
        val now = System.currentTimeMillis()
        val d0 = dateKeyDaysAgo(0)
        val d1 = dateKeyDaysAgo(1)
        val d2 = dateKeyDaysAgo(2)
        val d3 = dateKeyDaysAgo(3)
        val d4 = dateKeyDaysAgo(4)
        val d5 = dateKeyDaysAgo(5)
        val d6 = dateKeyDaysAgo(6)
        return listOf(
            WorkoutEntity("seed_w1", "杠铃卧推 & 上肢力量", "STRENGTH", 45, 360, true, d0, "4x8 @ 70kg", now - 10000, sets = 4, reps = 8, weightKg = 70.0),
            WorkoutEntity("seed_w2", "间歇冲刺跑 HIIT", "HIIT", 20, 240, false, d0, "10x30s max effort", now - 8000, distanceKm = 3.2, avgPaceSecPerKm = 375),
            WorkoutEntity("seed_w3", "肩袖与胸椎拉伸", "MOBILITY", 15, 65, false, d0, "Post-session cooldown", now - 6000),
            WorkoutEntity("seed_w4", "深蹲与硬拉强化", "STRENGTH", 55, 480, true, d1, "5x5 compound", now - 86400000, sets = 5, reps = 5, weightKg = 100.0),
            WorkoutEntity("seed_w5", "Zone 2 慢跑", "CARDIO", 40, 340, true, d2, "HR 138 bpm", now - 86400000 * 2, distanceKm = 6.5, avgPaceSecPerKm = 369),
            WorkoutEntity("seed_w6", "背阔与引体向上", "STRENGTH", 50, 410, true, d3, "Weighted pull-ups", now - 86400000 * 3, sets = 4, reps = 10, weightKg = 15.0),
            WorkoutEntity("seed_w7", "波比跳燃脂循环", "HIIT", 25, 310, true, d4, "Tabata 5 rounds", now - 86400000 * 4),
            WorkoutEntity("seed_w8", "核心稳定性训练", "MOBILITY", 30, 180, true, d5, "Hollow hold & planks", now - 86400000 * 5),
            WorkoutEntity("seed_w9", "爬坡快走有氧", "CARDIO", 45, 370, true, d6, "12% incline", now - 86400000 * 6, distanceKm = 4.1, avgPaceSecPerKm = 658),
        )
    }

    fun sampleMeals(): List<MealEntity> {
        val now = System.currentTimeMillis()
        val d0 = dateKeyDaysAgo(0)
        val d1 = dateKeyDaysAgo(1)
        val d2 = dateKeyDaysAgo(2)
        val d3 = dateKeyDaysAgo(3)
        val d4 = dateKeyDaysAgo(4)
        val d5 = dateKeyDaysAgo(5)
        val d6 = dateKeyDaysAgo(6)
        return listOf(
            MealEntity("seed_m1", "燕麦蛋清蓝莓碗", "BREAKFAST", 420, 32, 54, 9, d0, now - 20000),
            MealEntity("seed_m2", "香煎鸡胸糙米饭", "LUNCH", 640, 52, 68, 16, d0, now - 15000),
            MealEntity("seed_m3", "希腊酸奶坚果", "SNACK", 260, 18, 20, 11, d0, now - 9000),
            MealEntity("seed_m4", "牛肉西兰花能量餐", "DINNER", 2080, 145, 190, 62, d1, now - 86400000),
            MealEntity("seed_m5", "全天均衡减脂餐", "LUNCH", 1950, 138, 175, 58, d2, now - 86400000 * 2),
            MealEntity("seed_m6", "高蛋白训练日饮食", "DINNER", 2240, 160, 215, 65, d3, now - 86400000 * 3),
            MealEntity("seed_m7", "清爽低卡饮食", "LUNCH", 1890, 132, 160, 55, d4, now - 86400000 * 4),
            MealEntity("seed_m8", "三文鱼牛油果碗", "DINNER", 2120, 142, 185, 70, d5, now - 86400000 * 5),
            MealEntity("seed_m9", "周日恢复日饮食", "LUNCH", 2010, 130, 195, 60, d6, now - 86400000 * 6),
        )
    }

    fun sampleWeights(): List<WeightEntity> {
        val now = System.currentTimeMillis()
        val points = listOf(
            Triple(6, 73.8, 18.2),
            Triple(5, 73.5, 18.1),
            Triple(4, 73.4, 18.0),
            Triple(3, 73.1, 17.8),
            Triple(2, 72.9, 17.7),
            Triple(1, 72.6, 17.6),
            Triple(0, 72.4, 17.4),
        )
        return points.map { (daysAgo, kg, bf) ->
            val key = dateKeyDaysAgo(daysAgo.toLong())
            WeightEntity(
                id = "seed_wt_$daysAgo",
                weightKg = kg,
                dateKey = key,
                note = if (daysAgo == 0) "空腹晨重" else "",
                updatedAtMs = now - daysAgo * 86400000L,
                bodyFatPercent = bf,
            )
        }
    }

    fun sampleRatings(): List<DailyRatingEntity> {
        val now = System.currentTimeMillis()
        val scores = listOf(
            6 to 7, 5 to 8, 4 to 8, 3 to 9, 2 to 8, 1 to 9, 0 to 9,
        )
        return scores.map { (daysAgo, score) ->
            DailyRatingEntity(
                dateKey = dateKeyDaysAgo(daysAgo.toLong()),
                score = score,
                tagsCsv = if (daysAgo % 2 == 0) "自律|爆发力" else "控糖|早睡",
                note = if (daysAgo == 0) "状态拉满，卧推稳步突破" else "",
                updatedAtMs = now - daysAgo * 86400000L,
            )
        }
    }
}
