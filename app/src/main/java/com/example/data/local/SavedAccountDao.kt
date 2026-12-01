package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedAccountDao {
    @Query("SELECT * FROM saved_accounts ORDER BY id ASC")
    fun observeAll(): Flow<List<SavedAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: SavedAccountEntity)

    @Query("DELETE FROM saved_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_accounts")
    suspend fun clearAll()
}
