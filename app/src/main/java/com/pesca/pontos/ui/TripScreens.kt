package com.pesca.pontos.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phishing
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.pesca.pontos.Weather
import com.pesca.pontos.data.Catch
import com.pesca.pontos.data.Trip
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- textos ----------

private val ptBR = Locale("pt", "BR")
private val weekdayFmt = DateTimeFormatter.ofPattern("EEEE, dd/MM", ptBR)
private val weekdayYearFmt = DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", ptBR)
private val shortFmt = DateTimeFormatter.ofPattern("dd/MM", ptBR)
private val hourFmt = DateTimeFormatter.ofPattern("HH:mm", ptBR)

private fun localDay(m: Long): LocalDate = Instant.ofEpochMilli(m).atZone(ZoneId.systemDefault()).toLocalDate()
fun isToday(m: Long) = localDay(m) == LocalDate.now()

/** "Sábado, 28/11" (com o ano se não for deste ano). */
fun tripDayLabel(m: Long): String {
    val d = localDay(m)
    val fmt = if (d.year == LocalDate.now().year) weekdayFmt else weekdayYearFmt
    return fmt.format(d).replaceFirstChar { it.titlecase(ptBR) }
}

fun shortDay(m: Long): String = shortFmt.format(localDay(m))
fun hourOf(m: Long): String = hourFmt.format(Instant.ofEpochMilli(m).atZone(ZoneId.systemDefault()))

fun fishCount(n: Int) = when (n) { 0 -> "Nenhum peixe"; 1 -> "1 peixe"; else -> "$n peixes" }

/** "5h30" / "40 min". */
fun durationLabel(ms: Long): String {
    val min = ms / 60_000
    return if (min < 60) "$min min" else "${min / 60}h" + (min % 60).let { if (it == 0L) "" else "%02d".format(it) }
}

/** Primeiro clima conhecido entre os peixes da pescaria. */
private fun tripWeather(list: List<Catch>): Catch? = list.sortedBy { it.caughtAt }.firstOrNull { it.weatherFetched && it.weatherTemp != null }

// ---------- cartão de pescaria (tela do ponto) ----------

@Composable
fun TripCard(trip: Trip, catches: List<Catch>, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tripDayLabel(trip.startedAt), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (isToday(trip.startedAt)) TodayTag()
                }
                if (trip.name.isNotBlank()) Text(trip.name, style = MaterialTheme.typography.bodyMedium)
                val first = catches.minOfOrNull { it.caughtAt }
                val last = catches.maxOfOrNull { it.caughtAt }
                val meta = listOfNotNull(
                    when {
                        first == null -> null
                        first == last -> hourOf(first)
                        else -> "${hourOf(first)} – ${hourOf(last!!)}"
                    },
                    fishCount(catches.size),
                    tripWeather(catches)?.weatherTemp?.let { "${it.toInt()} °C" },
                ).joinToString(" · ")
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val species = catches.map { it.species }.distinct()
                if (species.isNotEmpty()) {
                    Text(species.joinToString(", "), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            StackedThumbs(catches.mapNotNull { it.photos.firstOrNull() }.take(3))
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TodayTag() {
    Surface(color = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary, shape = RoundedCornerShape(50)) {
        Text("hoje", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
    }
}

/** Miniaturas sobrepostas. */
@Composable
private fun StackedThumbs(photos: List<String>) {
    if (photos.isEmpty()) return
    val size = 40.dp
    val step = 28.dp
    Box(Modifier.width(size + step * (photos.size - 1)).height(size)) {
        photos.forEachIndexed { i, p ->
            AsyncImage(
                model = File(p),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = step * i)
                    .size(size)
                    .clip(RoundedCornerShape(10.dp))
                    .border(2.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp)),
            )
        }
    }
}

// ---------- tela de uma pescaria ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripScreen(
    tripId: Long,
    onBack: () -> Unit,
    onAddCatch: (spotId: Long, tripId: Long) -> Unit,
    onOpenCatch: (Long) -> Unit,
) {
    val context = LocalContext.current
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val tripFlow = remember(tripId) { repo.trips.observe(tripId) }
    val catchesFlow = remember(tripId) { repo.catches.observeForTrip(tripId) }
    val trip by tripFlow.collectAsState(initial = null)
    val catches by catchesFlow.collectAsState(initial = emptyList())
    var spotName by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var mergeOptions by remember { mutableStateOf<List<Pair<Trip, Int>>?>(null) }

    LaunchedEffect(tripId) {
        val t = repo.trips.get(tripId)
        if (t == null) { onBack(); return@LaunchedEffect }
        spotName = repo.spots.get(t.spotId)?.name ?: ""
        loaded = true
        repo.fillMissingWeather()
    }
    // a pescaria foi apagada ou juntada com outra
    LaunchedEffect(trip, loaded) { if (loaded && trip == null) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(trip?.let { "Pescaria de ${shortDay(it.startedAt)}" } ?: "", maxLines = 1)
                        if (spotName.isNotBlank()) Text(spotName, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais opções") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Mudar data") }, onClick = {
                            menu = false
                            val t = trip ?: return@DropdownMenuItem
                            val d = localDay(t.startedAt)
                            DatePickerDialog(context, { _, y, m, day ->
                                scope.launch { repo.changeTripDay(t, LocalDate.of(y, m + 1, day)) }
                            }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                        })
                        DropdownMenuItem(text = { Text("Juntar com outra pescaria") }, onClick = {
                            menu = false
                            val t = trip ?: return@DropdownMenuItem
                            scope.launch {
                                val others = repo.trips.listForSpot(t.spotId).filter { it.id != t.id }
                                mergeOptions = others.map { it to repo.catches.listForTrip(it.id).size }
                            }
                        })
                        DropdownMenuItem(text = { Text("Apagar pescaria") }, onClick = { menu = false; confirmDelete = true })
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        bottomBar = {
            val t = trip
            if (t != null) {
                Button(
                    onClick = { onAddCatch(t.spotId, t.id) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp)
                        .height(52.dp),
                ) {
                    Icon(Icons.Default.Add, null)
                    Text("  Registrar peixe nesta pescaria")
                }
            }
        },
    ) { padding ->
        val t = trip ?: return@Scaffold
        LazyColumn(
            Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(tripDayLabel(t.startedAt), style = MaterialTheme.typography.titleMedium)
            }
            item {
                val first = catches.minOfOrNull { it.caughtAt }
                val last = catches.maxOfOrNull { it.caughtAt }
                val w = tripWeather(catches)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("${catches.size}", if (catches.size == 1) "peixe" else "peixes", Modifier.weight(1f))
                    StatBox(
                        when {
                            first == null -> "—"
                            first == last -> hourOf(first)
                            else -> durationLabel(last!! - first)
                        },
                        when {
                            first == null -> "sem horário"
                            first == last -> "horário"
                            else -> "${hourOf(first)}–${hourOf(last!!)}"
                        },
                        Modifier.weight(1f),
                    )
                    StatBox(
                        w?.weatherTemp?.let { "${it.toInt()} °C" } ?: "—",
                        w?.let { Weather.describe(it.weatherCode) } ?: "clima",
                        Modifier.weight(1f),
                    )
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Text("Peixes desta pescaria", style = MaterialTheme.typography.titleMedium)
            }
            if (catches.isEmpty()) {
                item {
                    Text(
                        "Nenhum peixe ainda. Toque em \"Registrar peixe nesta pescaria\".",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(catches, key = { it.id }) { c -> CatchRow(c) { onOpenCatch(c.id) } }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Apagar pescaria?") },
            text = {
                Text(
                    if (catches.isEmpty()) "A pescaria será apagada."
                    else "A pescaria e ${fishCount(catches.size).lowercase()} registrado(s) nela (com as fotos) serão apagados. Não dá para desfazer."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    val t = trip ?: return@TextButton
                    scope.launch { repo.deleteTrip(t) }
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    mergeOptions?.let { options ->
        AlertDialog(
            onDismissRequest = { mergeOptions = null },
            title = { Text("Juntar com qual pescaria?") },
            text = {
                if (options.isEmpty()) {
                    Text("Este ponto não tem outra pescaria.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Os peixes desta pescaria passam para a escolhida, e esta deixa de existir.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        options.forEach { (other, n) ->
                            Text(
                                "${tripDayLabel(other.startedAt)} · ${hourOf(other.startedAt)} · ${fishCount(n).lowercase()}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        mergeOptions = null
                                        val t = trip ?: return@clickable
                                        scope.launch { repo.mergeTrips(t, other) }
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { mergeOptions = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun StatBox(value: String, label: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

// ---------- fotos do cartão do mapa ----------

/**
 * Até [max] fotos de peixes do ponto, sorteadas tentando pegar pescarias diferentes.
 * [exclude] evita repetir a foto que já está no banner.
 */
fun randomFishPhotos(catches: List<Catch>, max: Int = 4, exclude: String? = null): List<String> {
    val byTrip = catches.filter { it.photos.isNotEmpty() }.groupBy { it.tripId }
        .mapValues { (_, list) -> list.flatMap { it.photos }.filter { it != exclude }.shuffled() }
        .filterValues { it.isNotEmpty() }
    val picked = mutableListOf<String>()
    val queues = byTrip.values.shuffled().map { it.toMutableList() }
    // uma de cada pescaria, rodando até completar
    while (picked.size < max && queues.any { it.isNotEmpty() }) {
        for (q in queues) {
            if (picked.size >= max) break
            if (q.isNotEmpty()) picked += q.removeAt(0)
        }
    }
    return picked
}

@Composable
fun FishThumbRow(photos: List<String>) {
    if (photos.isEmpty()) return
    var viewer by remember { mutableStateOf<Int?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEachIndexed { i, p ->
            AsyncImage(
                model = File(p),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { viewer = i },
            )
        }
    }
    viewer?.let { PhotoViewer(photos, it) { viewer = null } }
}

@Composable
fun BannerPhoto(path: String, height: Int, label: String? = null, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (label != null) {
            Surface(
                color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f),
                contentColor = androidx.compose.ui.graphics.Color.White,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            ) { Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) }
        }
    }
}

/** Ícone usado quando o peixe não tem foto (reaproveitado em listas). */
@Composable
fun NoPhotoFish(size: Int = 72) {
    Icon(Icons.Default.Phishing, null, Modifier.size(size.dp).padding(16.dp))
}
