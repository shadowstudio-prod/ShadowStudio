package com.shadowhub.studio.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shadowhub.studio.data.model.CustomAppEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomAppDao {

    /** All custom entries, newest first. */
    @Query("SELECT * FROM custom_app_entry ORDER BY createdAt DESC")
    fun getAllFlow(): Flow<List<CustomAppEntry>>

    @Query("SELECT * FROM custom_app_entry ORDER BY createdAt DESC")
    suspend fun getAll(): List<CustomAppEntry>

    /** App-type entries only. */
    @Query("SELECT * FROM custom_app_entry WHERE isService = 0")
    suspend fun getAllApps(): List<CustomAppEntry>

    /** Service-type entries only. */
    @Query("SELECT * FROM custom_app_entry WHERE isService = 1")
    suspend fun getAllServices(): List<CustomAppEntry>

    @Query("SELECT * FROM custom_app_entry WHERE id = :id")
    suspend fun getById(id: String): CustomAppEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CustomAppEntry)

    @Query("DELETE FROM custom_app_entry WHERE id = :id")
    suspend fun deleteById(id: String)
}
