package uz.daywise.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/* ---------------- Entities ---------------- */

/** A to-do item. Dates are stored as ISO strings "yyyy-MM-dd". isRepeating = a daily habit. */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isDone: Boolean = false,
    val dueDate: String,
    val estimatedCost: Long? = null,
    val category: String,
    val isRepeating: Boolean = false,
    /** Optional "HH:mm" — a notification fires at this time on dueDate. */
    val dueTime: String? = null,
)

/** Money spent. taskId links it to the task it came from (null = a stand-alone expense, e.g. a taxi). */
@Entity(
    tableName = "expenses",
    foreignKeys = [ForeignKey(
        entity = Task::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = ForeignKey.SET_NULL,
    )],
    indices = [Index("taskId"), Index("date")],
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val category: String,
    val date: String,
    val note: String = "",
    val taskId: Long? = null,
)

/** One row per day a habit was done, used to compute the streak. */
@Entity(
    tableName = "habit_logs",
    primaryKeys = ["taskId", "date"],
    foreignKeys = [ForeignKey(
        entity = Task::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class HabitLog(val taskId: Long, val date: String)

data class CategoryTotal(val category: String, val total: Long)

/* ---------------- DAOs ---------------- */

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY dueDate, id")
    fun observeAll(): Flow<List<Task>>

    @Insert suspend fun insert(task: Task): Long
    @Update suspend fun update(task: Task)
    @Delete suspend fun delete(task: Task)

    @Query("SELECT COUNT(*) FROM tasks WHERE isRepeating = 0 AND isDone = 0 AND dueDate <= :today")
    suspend fun countOpen(today: String): Int

    @Query("SELECT * FROM tasks")
    suspend fun all(): List<Task>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun byId(id: Long): Task?
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<Expense>>

    /** Monthly totals per category; month = "yyyy-MM". */
    @Query("SELECT category, SUM(amount) AS total FROM expenses WHERE date LIKE :month || '%' GROUP BY category ORDER BY total DESC")
    fun observeMonthTotals(month: String): Flow<List<CategoryTotal>>

    @Insert suspend fun insert(expense: Expense): Long
    @Delete suspend fun delete(expense: Expense)

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE date LIKE :month || '%'")
    suspend fun monthTotal(month: String): Long

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE date = :date")
    suspend fun dayTotal(date: String): Long

    @Query("SELECT * FROM expenses")
    suspend fun all(): List<Expense>

    @Query("DELETE FROM expenses WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: Long)

    @Query("DELETE FROM expenses WHERE taskId = :taskId AND date = :date")
    suspend fun deleteForTaskOn(taskId: Long, date: String)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habit_logs")
    fun observeAll(): Flow<List<HabitLog>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(log: HabitLog)
    @Delete suspend fun delete(log: HabitLog)

    @Query("SELECT * FROM habit_logs")
    suspend fun all(): List<HabitLog>
}

/* ---------------- Database ---------------- */

@Database(entities = [Task::class, Expense::class, HabitLog::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao
    abstract fun expenses(): ExpenseDao
    abstract fun habits(): HabitDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "daywise.db")
                .build().also { instance = it }
        }
    }
}
