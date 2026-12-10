package com.highlight.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeOne(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun find(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SegmentDao {
    @Query("SELECT * FROM transcript_segments WHERE projectId = :projectId ORDER BY ordinal")
    fun observeForProject(projectId: String): Flow<List<TranscriptSegmentEntity>>

    @Query("DELETE FROM transcript_segments WHERE projectId = :projectId")
    suspend fun deleteForProject(projectId: String)

    @Insert
    suspend fun insertAll(segments: List<TranscriptSegmentEntity>)
}

@Dao
interface HighlightDao {
    @Query("SELECT * FROM highlights WHERE projectId = :projectId ORDER BY favorite DESC, score DESC, startMs")
    fun observeForProject(projectId: String): Flow<List<HighlightEntity>>

    @Query("DELETE FROM highlights WHERE projectId = :projectId AND manual = 0")
    suspend fun deleteSuggestionsForProject(projectId: String)

    @Query("SELECT * FROM highlights WHERE projectId = :projectId AND manual = 0")
    suspend fun suggestionsForProject(projectId: String): List<HighlightEntity>

    @Query("SELECT * FROM highlights WHERE id = :id LIMIT 1")
    suspend fun find(id: String): HighlightEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(highlight: HighlightEntity)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(
    entities = [ProjectEntity::class, TranscriptSegmentEntity::class, HighlightEntity::class],
    version = 1,
    exportSchema = true
)
abstract class HighlightDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun segmentDao(): SegmentDao
    abstract fun highlightDao(): HighlightDao

    companion object {
        @Volatile private var instance: HighlightDatabase? = null

        fun get(context: Context): HighlightDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                HighlightDatabase::class.java,
                "highlight.db"
            ).build().also { instance = it }
        }
    }
}

