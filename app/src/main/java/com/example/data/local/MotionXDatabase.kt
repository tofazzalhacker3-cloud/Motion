package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String,
    val aspectRatio: String,
    val sceneCount: Int,
    val durationSec: Float,
    val projectJson: String,
    val updatedAt: Long
)

@Entity(tableName = "custom_characters")
data class CustomCharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String,
    val isFemale: Boolean,
    val isElder: Boolean,
    val isChild: Boolean,
    val outfitKind: String,
    val skinColorHex: Long,
    val hairColorHex: Long,
    val shirtColorHex: Long,
    val pantsColorHex: Long,
    val hasGlasses: Boolean,
    val hasCap: Boolean,
    val updatedAt: Long
)

@Dao
interface MotionXDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    @Query("SELECT * FROM custom_characters ORDER BY updatedAt DESC")
    fun observeCustomCharacters(): Flow<List<CustomCharacterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacter(character: CustomCharacterEntity)

    @Query("DELETE FROM custom_characters WHERE id = :id")
    suspend fun deleteCharacter(id: String)
}

@Database(
    entities = [ProjectEntity::class, CustomCharacterEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MotionXDatabase : RoomDatabase() {
    abstract fun dao(): MotionXDao

    companion object {
        @Volatile
        private var INSTANCE: MotionXDatabase? = null

        fun getInstance(context: Context): MotionXDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MotionXDatabase::class.java,
                    "motionx_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
