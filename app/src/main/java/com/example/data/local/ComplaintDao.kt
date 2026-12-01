package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ComplaintDao {
    @Query(
        "SELECT id, timestampText, category, severity, roadName, district, status, isSynced, createdAtMillis " +
            "FROM complaints ORDER BY isSynced ASC, createdAtMillis DESC"
    )
    fun observeComplaintListItems(): Flow<List<ComplaintListTuple>>

    @Query("SELECT * FROM complaints WHERE id = :id LIMIT 1")
    fun observeComplaintById(id: String): Flow<ComplaintEntity?>

    @Query("SELECT * FROM complaints WHERE id = :id LIMIT 1")
    suspend fun getComplaintById(id: String): ComplaintEntity?

    @Query("SELECT * FROM complaints WHERE isSynced = 0 ORDER BY createdAtMillis ASC")
    suspend fun getUnsyncedComplaints(): List<ComplaintEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComplaint(complaint: ComplaintEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComplaints(complaints: List<ComplaintEntity>)

    @Update
    suspend fun updateComplaint(complaint: ComplaintEntity)

    @Query("DELETE FROM complaints WHERE id = :id")
    suspend fun deleteComplaintById(id: String)

    @Query("DELETE FROM complaints WHERE isSynced = 1")
    suspend fun deleteAllSyncedComplaints()

    @Query("DELETE FROM complaints")
    suspend fun deleteAllComplaints()

    @Transaction
    suspend fun replaceSyncedComplaints(remoteComplaints: List<ComplaintEntity>) {
        deleteAllSyncedComplaints()
        if (remoteComplaints.isNotEmpty()) {
            insertComplaints(remoteComplaints)
        }
    }
}
