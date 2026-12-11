package com.pesca.pontos

import android.app.Application
import androidx.room.withTransaction
import com.pesca.pontos.data.AppDatabase
import com.pesca.pontos.data.Catch
import com.pesca.pontos.data.PhotoStore
import com.pesca.pontos.data.Spot
import com.pesca.pontos.data.Trail
import com.pesca.pontos.data.TrailMark
import com.pesca.pontos.data.Trip
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class PescaApp : Application() {
    lateinit var repo: Repository
        private set
    lateinit var settings: Settings
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.create(this), PhotoStore(this))
        settings = Settings(this)
    }
}

/** Ponto único de acesso aos dados. Cuida também de apagar fotos que saíram de uso. */
class Repository(private val db: AppDatabase, val photos: PhotoStore) {
    /** Troca tudo do banco pelo conteúdo de um backup, de uma vez só (ou tudo, ou nada). */
    suspend fun replaceAll(
        newSpots: List<Spot>,
        newCatches: List<Catch>,
        newTrails: List<Trail> = emptyList(),
        newMarks: List<TrailMark> = emptyList(),
        newTrips: List<Trip> = emptyList(),
        newChecklists: List<com.pesca.pontos.data.Checklist>? = null,
        newChecklistItems: List<com.pesca.pontos.data.ChecklistItem> = emptyList(),
    ) {
        db.withTransaction {
            // backups antigos não têm check-lists: nesse caso os do celular são mantidos
            if (newChecklists != null) {
                checklists.deleteAllItems()
                checklists.deleteAll()
                checklists.insertAll(newChecklists)
                checklists.insertItems(newChecklistItems)
            }
            trails.deleteAllMarks()
            trails.deleteAll()
            catches.deleteAll()
            trips.deleteAll()
            spots.deleteAll()
            spots.insertAll(newSpots)
            trips.insertAll(newTrips)
            catches.insertAll(newCatches)
            trails.insertAll(newTrails)
            trails.insertMarks(newMarks)
        }
        organizeLooseCatches()
    }

    val trips get() = db.tripDao()
    val checklists get() = db.checklistDao()

    suspend fun duplicateChecklist(id: Long): Long = db.withTransaction {
        val c = checklists.get(id) ?: return@withTransaction 0L
        val now = System.currentTimeMillis()
        val newId = checklists.insert(com.pesca.pontos.data.Checklist(name = "${c.name} (cópia)", createdAt = now, updatedAt = now))
        checklists.insertItems(checklists.items(id).map { it.copy(id = 0, checklistId = newId, done = false) })
        newId
    }

    // ---------- pescarias ----------

    private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    private fun startOf(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** A pescaria mais nova do ponto no dia de [at]; se não houver, cria uma (o primeiro peixe do dia cria a pescaria). */
    suspend fun tripForDay(spotId: Long, at: Long): Long {
        val day = dayOf(at)
        trips.latestBetween(spotId, startOf(day), startOf(day.plusDays(1)))?.let { return it.id }
        return trips.insert(Trip(spotId = spotId, startedAt = at))
    }

    /**
     * Coloca em pescarias os peixes que ainda não têm uma (backups antigos, versões antigas).
     * Agrupa por ponto e por dia. Pode rodar quantas vezes quiser: só mexe nos soltos.
     */
    suspend fun organizeLooseCatches() {
        val loose = catches.listLoose()
        if (loose.isEmpty()) return
        db.withTransaction {
            for (c in loose) catches.update(c.copy(tripId = tripForDay(c.spotId, c.caughtAt)))
        }
    }

    suspend fun newTrip(spotId: Long): Long = trips.insert(Trip(spotId = spotId, startedAt = System.currentTimeMillis()))

    /** Passa os peixes de [from] para [into] e apaga [from]. */
    suspend fun mergeTrips(from: Trip, into: Trip) = db.withTransaction {
        catches.moveTrip(from.id, into.id)
        if (from.startedAt < into.startedAt && dayOf(from.startedAt) == dayOf(into.startedAt)) {
            trips.update(into.copy(startedAt = from.startedAt))
        }
        trips.delete(from)
    }

    /** Muda o dia da pescaria; os peixes vão junto, mantendo o horário. O clima é buscado de novo. */
    suspend fun changeTripDay(t: Trip, newDay: LocalDate) = db.withTransaction {
        val zone = ZoneId.systemDefault()
        val days = newDay.toEpochDay() - dayOf(t.startedAt).toEpochDay()
        if (days == 0L) return@withTransaction
        fun shift(m: Long) = Instant.ofEpochMilli(m).atZone(zone).plusDays(days).toInstant().toEpochMilli()
        trips.update(t.copy(startedAt = shift(t.startedAt)))
        for (c in catches.listForTrip(t.id)) {
            catches.update(c.copy(caughtAt = shift(c.caughtAt), weatherFetched = false))
        }
    }

    /** Apaga a pescaria e os peixes dela (com as fotos). */
    suspend fun deleteTrip(t: Trip) {
        val list = catches.listForTrip(t.id)
        db.withTransaction {
            list.forEach { catches.delete(it) }
            trips.delete(t)
        }
        photos.delete(list.flatMap { it.photos })
    }

    val trails get() = db.trailDao()

    /** Caminho que o mapa deve começar a seguir (pedido feito na tela do ponto). */
    var followTrailId by mutableStateOf<Long?>(null)

    /** Caminho em que o usuário vai tocar no mapa para adicionar uma marcação. */
    var addMarkTrailId by mutableStateOf<Long?>(null)

    /** Caminho lido de um QR, esperando confirmação. */
    var pendingTrailImport by mutableStateOf<com.pesca.pontos.trail.SharedTrail?>(null)

    suspend fun saveTrail(trail: Trail, marks: List<TrailMark>): Long = db.withTransaction {
        val id = trails.insert(trail)
        trails.insertMarks(marks.map { it.copy(trailId = id) })
        id
    }

    /** Importa um caminho recebido: cria o ponto de destino se ainda não existir um igual por perto. */
    suspend fun importTrail(t: com.pesca.pontos.trail.SharedTrail): Long {
        var spotId: Long? = null
        t.spot?.let { sp ->
            val existing = spots.listAll().firstOrNull {
                com.pesca.pontos.trail.Geo.dist(
                    com.pesca.pontos.trail.P(it.latitude, it.longitude),
                    com.pesca.pontos.trail.P(sp.latitude, sp.longitude),
                ) < 40
            }
            spotId = existing?.id ?: spots.insert(
                Spot(name = sp.name, notes = sp.notes, latitude = sp.latitude, longitude = sp.longitude, color = sp.color, mainFish = sp.mainFish)
            )
        }
        val pts = t.points
        return saveTrail(
            Trail(
                name = t.name, spotId = spotId, durationMs = t.durationMs,
                distanceM = com.pesca.pontos.trail.Geo.length(pts), points = com.pesca.pontos.trail.Geo.encode(pts),
            ),
            t.marks.map { TrailMark(trailId = 0, latitude = it.p.lat, longitude = it.p.lng, type = it.type, label = it.label) },
        )
    }

    val spots = db.spotDao()
    val catches = db.catchDao()

    /** Ponto lido de um QR code, esperando o usuário conferir e salvar. */
    var pendingImport: SharedSpot? = null

    suspend fun saveSpot(spot: Spot, originalPhotos: List<String>): Long {
        val id = if (spot.id == 0L) spots.insert(spot) else { spots.update(spot); spot.id }
        photos.delete(originalPhotos - spot.photos.toSet())
        return id
    }

    /** Preenche o clima dos pontos e peixes registrados sem internet. Para na primeira falha (provavelmente sem sinal). */
    suspend fun fillMissingWeather() {
        for (s in spots.listWithoutWeather()) {
            val w = Weather.fetch(s.latitude, s.longitude, s.createdAt) ?: return
            spots.update(
                s.copy(
                    weatherTemp = w.tempC, weatherCode = w.code, weatherWind = w.windKmh,
                    weatherHumidity = w.humidity, weatherFetched = true,
                )
            )
        }
        for (c in catches.listWithoutWeather()) {
            val s = spots.get(c.spotId) ?: continue
            val w = Weather.fetch(s.latitude, s.longitude, c.caughtAt) ?: return
            catches.update(
                c.copy(
                    weatherTemp = w.tempC, weatherCode = w.code, weatherWind = w.windKmh,
                    weatherHumidity = w.humidity, weatherFetched = true,
                )
            )
        }
    }

    suspend fun deleteSpot(spot: Spot) {
        trails.unlinkSpot(spot.id)
        val catchPhotos = catches.listForSpot(spot.id).flatMap { it.photos }
        spots.delete(spot) // capturas são apagadas em cascata
        photos.delete(spot.photos + catchPhotos)
    }

    /**
     * Salva o peixe e decide a pescaria:
     *  - [chosenTrip] (registrado de dentro de uma pescaria) tem prioridade;
     *  - editando, continua na mesma pescaria, a não ser que a data tenha mudado de dia;
     *  - senão, vai para a pescaria mais nova do dia no ponto (criando uma, se for o primeiro do dia).
     */
    suspend fun saveCatch(c0: Catch, originalPhotos: List<String>, chosenTrip: Long? = null): Long {
        val current = c0.tripId?.let { trips.get(it) }
        val tripId = when {
            chosenTrip != null && trips.get(chosenTrip) != null -> chosenTrip
            current != null && current.spotId == c0.spotId && dayOf(current.startedAt) == dayOf(c0.caughtAt) -> current.id
            else -> tripForDay(c0.spotId, c0.caughtAt)
        }
        val c = c0.copy(tripId = tripId)
        val id = if (c.id == 0L) catches.insert(c) else { catches.update(c); c.id }
        photos.delete(originalPhotos - c.photos.toSet())
        return id
    }

    suspend fun deleteCatch(c: Catch) {
        catches.delete(c)
        photos.delete(c.photos)
    }
}
