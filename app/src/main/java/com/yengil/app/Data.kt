package com.yengil.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow

@Entity data class Profile(
    @PrimaryKey val id: Int = 1, val name: String, val male: Boolean, val age: Int,
    val heightCm: Double, val weightKg: Double, val goalKg: Double, val activity: Int,
    val pregnant: Boolean, val breastfeeding: Boolean, val diabetes: Boolean
)
@Entity data class Meal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val day: Long, val ts: Long, val type: Int,
    val name: String, val grams: Double, val kcal: Double, val protein: Double, val fat: Double,
    val carbs: Double, val approx: Boolean = false
)
@Entity data class SavedFood(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val kcal100: Double,
    val p100: Double, val f100: Double, val c100: Double, val grams: Double, val custom: Boolean
)
@Entity data class WeightEntry(@PrimaryKey val day: Long, val kg: Double)
@Entity data class WaterEntry(@PrimaryKey val day: Long, val ml: Int)
@Entity data class StepEntry(@PrimaryKey val day: Long, val steps: Int)
@Entity data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val day: Long, val name: String,
    val minutes: Int, val kcal: Int
)

@Dao interface AppDao {
    @Query("SELECT * FROM Profile WHERE id=1") fun profile(): Flow<Profile?>
    @Query("SELECT * FROM Profile WHERE id=1") suspend fun profileOnce(): Profile?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveProfile(p: Profile)

    @Query("SELECT * FROM Meal WHERE day=:d ORDER BY ts") fun mealsOn(d: Long): Flow<List<Meal>>
    @Query("SELECT * FROM Meal WHERE day BETWEEN :a AND :b ORDER BY ts") fun mealsBetween(a: Long, b: Long): Flow<List<Meal>>
    @Query("SELECT * FROM Meal WHERE id=:id") suspend fun meal(id: Long): Meal?
    @Insert suspend fun addMeal(m: Meal): Long
    @Update suspend fun updateMeal(m: Meal)
    @Query("DELETE FROM Meal WHERE id=:id") suspend fun deleteMeal(id: Long)

    @Query("SELECT * FROM SavedFood ORDER BY custom DESC, name") fun saved(): Flow<List<SavedFood>>
    @Insert suspend fun addSaved(s: SavedFood): Long
    @Query("DELETE FROM SavedFood WHERE id=:id") suspend fun deleteSaved(id: Long)

    @Query("SELECT * FROM WeightEntry ORDER BY day") fun weights(): Flow<List<WeightEntry>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWeight(w: WeightEntry)
    @Query("DELETE FROM WeightEntry WHERE day=:d") suspend fun deleteWeight(d: Long)

    @Query("SELECT * FROM WaterEntry WHERE day BETWEEN :a AND :b") fun waterBetween(a: Long, b: Long): Flow<List<WaterEntry>>
    @Query("SELECT ml FROM WaterEntry WHERE day=:d") suspend fun waterOnce(d: Long): Int?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWater(w: WaterEntry)

    @Query("SELECT * FROM StepEntry WHERE day BETWEEN :a AND :b") fun stepsBetween(a: Long, b: Long): Flow<List<StepEntry>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSteps(s: StepEntry)

    @Query("SELECT * FROM Workout WHERE day BETWEEN :a AND :b ORDER BY day DESC, id DESC") fun workoutsBetween(a: Long, b: Long): Flow<List<Workout>>
    @Insert suspend fun addWorkout(w: Workout): Long
    @Query("DELETE FROM Workout WHERE id=:id") suspend fun deleteWorkout(id: Long)

    // zaxira nusxa va tozalash
    @Query("SELECT * FROM Meal") suspend fun allMeals(): List<Meal>
    @Query("SELECT * FROM SavedFood") suspend fun allSaved(): List<SavedFood>
    @Query("SELECT * FROM WeightEntry") suspend fun allWeights(): List<WeightEntry>
    @Query("SELECT * FROM WaterEntry") suspend fun allWater(): List<WaterEntry>
    @Query("SELECT * FROM StepEntry") suspend fun allSteps(): List<StepEntry>
    @Query("SELECT * FROM Workout") suspend fun allWorkouts(): List<Workout>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMeals(l: List<Meal>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSavedList(l: List<SavedFood>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWeights(l: List<WeightEntry>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWaters(l: List<WaterEntry>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putStepList(l: List<StepEntry>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWorkouts(l: List<Workout>)
}

@Database(
    entities = [Profile::class, Meal::class, SavedFood::class, WeightEntry::class, WaterEntry::class, StepEntry::class, Workout::class],
    version = 1, exportSchema = false
)
abstract class Db : RoomDatabase() { abstract fun dao(): AppDao }

object Graph {
    lateinit var app: Context
    lateinit var db: Db
    lateinit var prefs: Prefs
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val dao get() = db.dao()
    fun init(c: Context) {
        app = c.applicationContext
        db = Room.databaseBuilder(app, Db::class.java, "yengil.db").build()
        prefs = Prefs(app)
    }
}

class YengilApp : android.app.Application() {
    override fun onCreate() { super.onCreate(); Graph.init(this) }
}
