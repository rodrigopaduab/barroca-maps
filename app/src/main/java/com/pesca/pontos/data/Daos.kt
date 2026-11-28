package com.pesca.pontos.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SpotDao {
    @Query("SELECT * FROM spots ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Spot>>

    @Query("SELECT * FROM spots WHERE id = :id")
    fun observe(id: Long): Flow<Spot?>

    @Query("SELECT * FROM spots WHERE id = :id")
    suspend fun get(id: Long): Spot?

    @Query("SELECT * FROM spots")
    suspend fun listAll(): List<Spot>

    @Query("SELECT * FROM spots WHERE weatherFetched = 0")
    suspend fun listWithoutWeather(): List<Spot>

    @Query("SELECT DISTINCT mainFish FROM spots WHERE mainFish != '' ORDER BY mainFish")
    fun observeMainFish(): Flow<List<String>>

    @Query("DELETE FROM spots")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(spots: List<Spot>)

    @Insert
    suspend fun insert(spot: Spot): Long

    @Update
    suspend fun update(spot: Spot)

    @Delete
    suspend fun delete(spot: Spot)
}

@Dao
interface CatchDao {
    @Query("SELECT * FROM catches WHERE spotId = :spotId ORDER BY caughtAt DESC")
    fun observeForSpot(spotId: Long): Flow<List<Catch>>

    @Query("SELECT * FROM catches WHERE spotId = :spotId")
    suspend fun listForSpot(spotId: Long): List<Catch>

    @Query("SELECT COUNT(*) AS catchCount, MAX(caughtAt) AS lastCatchAt FROM catches WHERE spotId = :spotId")
    fun observeSummary(spotId: Long): Flow<SpotSummary>

    @Query("SELECT * FROM catches WHERE id = :id")
    suspend fun get(id: Long): Catch?

    @Query("SELECT * FROM catches")
    suspend fun listAll(): List<Catch>

    @Query("SELECT * FROM catches WHERE weatherFetched = 0")
    suspend fun listWithoutWeather(): List<Catch>

    @Query("DELETE FROM catches")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(catches: List<Catch>)

    @Query("SELECT * FROM catches WHERE tripId = :tripId ORDER BY caughtAt DESC")
    fun observeForTrip(tripId: Long): Flow<List<Catch>>

    @Query("SELECT * FROM catches WHERE tripId = :tripId")
    suspend fun listForTrip(tripId: Long): List<Catch>

    /** Peixes que ainda não estão em nenhuma pescaria (ex.: vindos de backup antigo). */
    @Query("SELECT * FROM catches WHERE tripId IS NULL OR tripId NOT IN (SELECT id FROM trips) ORDER BY caughtAt")
    suspend fun listLoose(): List<Catch>

    @Query("UPDATE catches SET tripId = :to WHERE tripId = :from")
    suspend fun moveTrip(from: Long, to: Long)

    @Query("SELECT spotId, COUNT(*) AS n FROM catches GROUP BY spotId")
    fun observeCounts(): Flow<List<SpotCount>>

    @Query("SELECT DISTINCT species FROM catches ORDER BY species")
    suspend fun allSpecies(): List<String>

    @Insert
    suspend fun insert(c: Catch): Long

    @Update
    suspend fun update(c: Catch)

    @Delete
    suspend fun delete(c: Catch)
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips WHERE spotId = :spotId ORDER BY startedAt DESC, id DESC")
    fun observeForSpot(spotId: Long): Flow<List<Trip>>

    @Query("SELECT * FROM trips WHERE spotId = :spotId ORDER BY startedAt DESC, id DESC")
    suspend fun listForSpot(spotId: Long): List<Trip>

    @Query("SELECT * FROM trips WHERE id = :id")
    fun observe(id: Long): Flow<Trip?>

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun get(id: Long): Trip?

    /** A pescaria mais nova do ponto dentro de um dia [from, to). */
    @Query("SELECT * FROM trips WHERE spotId = :spotId AND startedAt >= :from AND startedAt < :to ORDER BY startedAt DESC, id DESC LIMIT 1")
    suspend fun latestBetween(spotId: Long, from: Long, to: Long): Trip?

    @Query("SELECT * FROM trips")
    suspend fun listAll(): List<Trip>

    @Query("DELETE FROM trips")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(trips: List<Trip>)

    @Insert
    suspend fun insert(t: Trip): Long

    @Update
    suspend fun update(t: Trip)

    @Delete
    suspend fun delete(t: Trip)
}
