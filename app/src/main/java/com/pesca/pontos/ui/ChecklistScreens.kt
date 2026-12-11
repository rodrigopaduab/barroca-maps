package com.pesca.pontos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pesca.pontos.data.Checklist
import com.pesca.pontos.data.ChecklistItem
import com.pesca.pontos.data.ChecklistSummary
import kotlinx.coroutines.launch

private val DoneGreen = Color(0xFF2E9E5B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DarkTopBar(title: String, subtitle: String? = null, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primary,
            titleContentColor = MaterialTheme.colorScheme.onPrimary,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

/** Diálogo simples para digitar um nome. */
@Composable
private fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onConfirm(text.trim()) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text.trim()) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ---------- lista de check-lists ----------

@Composable
fun ChecklistsScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val flow = remember { repo.checklists.observeSummaries() }
    val lists by flow.collectAsState(initial = null)
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { DarkTopBar("Check-lists", onBack = onBack) },
        bottomBar = {
            Button(
                onClick = { creating = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .height(52.dp),
            ) { Text("+ Novo check-list") }
        },
    ) { padding ->
        val all = lists ?: return@Scaffold
        LazyColumn(
            Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    if (all.isEmpty()) "Nenhum check-list ainda. Crie listas para conferir antes de sair: material, iscas, acampamento..."
                    else "Toque numa lista para marcar o que já está pronto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(all, key = { it.id }) { c -> ChecklistCard(c) { onOpen(c.id) } }
        }
    }

    if (creating) {
        NameDialog("Novo check-list", "", "Criar", onDismiss = { creating = false }) { name ->
            creating = false
            scope.launch { onOpen(repo.checklists.insert(Checklist(name = name))) }
        }
    }
}

@Composable
private fun ChecklistCard(c: ChecklistSummary, onClick: () -> Unit) {
    val complete = c.total > 0 && c.done == c.total
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        c.total == 0 -> "Lista vazia"
                        complete -> "${c.done} de ${c.total} feitos · tudo pronto"
                        else -> "${c.done} de ${c.total} feitos · editado ${if (isToday(c.updatedAt)) "hoje" else shortDay(c.updatedAt)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
                LinearProgressIndicator(
                    progress = { if (c.total == 0) 0f else c.done.toFloat() / c.total },
                    color = if (complete) DoneGreen else MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
            }
            Spacer(Modifier.width(12.dp))
            if (complete) Icon(Icons.Default.Check, "Tudo pronto", tint = DoneGreen, modifier = Modifier.size(26.dp))
            else Text("${c.done}/${c.total}", style = MaterialTheme.typography.titleMedium)
        }
    }
}

// ---------- um check-list ----------

@Composable
fun ChecklistScreen(checklistId: Long, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val repo = rememberRepo()
    val scope = rememberCoroutineScope()
    val listFlow = remember(checklistId) { repo.checklists.observe(checklistId) }
    val itemsFlow = remember(checklistId) { repo.checklists.observeItems(checklistId) }
    val checklist by listFlow.collectAsState(initial = null)
    val dbItems by itemsFlow.collectAsState(initial = emptyList())
    var loaded by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ChecklistItem?>(null) }
    var newText by remember { mutableStateOf("") }

    // cópia local para arrastar sem esperar o banco
    var items by remember { mutableStateOf<List<ChecklistItem>>(emptyList()) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(dbItems) { if (draggingId == null) items = dbItems }

    LaunchedEffect(checklistId) { if (repo.checklists.get(checklistId) == null) onBack() else loaded = true }
    LaunchedEffect(checklist, loaded) { if (loaded && checklist == null) onBack() }

    val todo = items.filter { !it.done }
    val done = items.filter { it.done }

    fun persistOrder() {
        val ordered = (items.filter { !it.done } + items.filter { it.done }).mapIndexed { i, it -> it.copy(position = i) }
        items = ordered
        scope.launch { repo.checklists.updateItems(ordered); repo.checklists.touch(checklistId) }
    }

    fun toggle(item: ChecklistItem) {
        scope.launch { repo.checklists.updateItem(item.copy(done = !item.done)); repo.checklists.touch(checklistId) }
    }

    fun addItem() {
        val text = newText.trim()
        if (text.isEmpty()) return
        newText = ""
        scope.launch {
            repo.checklists.insertItem(ChecklistItem(checklistId = checklistId, text = text, position = repo.checklists.nextPosition(checklistId)))
            repo.checklists.touch(checklistId)
        }
    }

    Scaffold(
        topBar = {
            DarkTopBar(
                checklist?.name ?: "",
                subtitle = if (items.isEmpty()) "Lista vazia" else "${done.size} de ${items.size} feitos",
                onBack = onBack,
            ) {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais opções") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; renaming = true })
                    DropdownMenuItem(text = { Text("Desmarcar tudo") }, onClick = {
                        menu = false
                        scope.launch { repo.checklists.uncheckAll(checklistId); repo.checklists.touch(checklistId) }
                    })
                    DropdownMenuItem(text = { Text("Duplicar lista") }, onClick = {
                        menu = false
                        scope.launch { repo.duplicateChecklist(checklistId).takeIf { it > 0 }?.let(onOpen) }
                    })
                    DropdownMenuItem(
                        text = { Text("Apagar check-list", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; confirmDelete = true },
                    )
                }
            }
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newText,
                        onValueChange = { newText = it },
                        placeholder = { Text("Adicionar item...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        // o teclado continua aberto para digitar vários itens seguidos
                        keyboardActions = KeyboardActions(onDone = { addItem() }),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { addItem() },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(52.dp),
                    ) { Icon(Icons.Default.Add, "Adicionar") }
                }
            }
        },
    ) { padding ->
        if (checklist == null) return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LinearProgressIndicator(
                progress = { if (items.isEmpty()) 0f else done.size.toFloat() / items.size },
                color = if (items.isNotEmpty() && todo.isEmpty()) DoneGreen else MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            if (items.isEmpty()) {
                Text(
                    "Digite os itens no campo de baixo. Depois é só tocar no quadrado para marcar o que já está feito.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (todo.isNotEmpty()) {
                SectionLabel("A fazer")
                ReorderableItems(
                    list = todo,
                    draggingId = draggingId,
                    onDragState = { draggingId = it },
                    onMove = { from, to -> items = moveWithin(items, todo, from, to) },
                    onDrop = { persistOrder() },
                    onToggle = ::toggle,
                    onEdit = { editing = it },
                )
            } else if (items.isNotEmpty()) {
                Text("Tudo pronto!", color = DoneGreen, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            }
            if (done.isNotEmpty()) {
                SectionLabel("Feito")
                ReorderableItems(
                    list = done,
                    draggingId = draggingId,
                    onDragState = { draggingId = it },
                    onMove = { from, to -> items = moveWithin(items, done, from, to) },
                    onDrop = { persistOrder() },
                    onToggle = ::toggle,
                    onEdit = { editing = it },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (renaming) {
        NameDialog("Renomear check-list", checklist?.name ?: "", "Salvar", onDismiss = { renaming = false }) { name ->
            renaming = false
            checklist?.let { c -> scope.launch { repo.checklists.update(c.copy(name = name, updatedAt = System.currentTimeMillis())) } }
        }
    }

    editing?.let { item ->
        var text by remember(item.id) { mutableStateOf(item.text) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Editar item") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    editing = null
                    scope.launch { repo.checklists.updateItem(item.copy(text = text.trim())); repo.checklists.touch(checklistId) }
                }) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    editing = null
                    scope.launch { repo.checklists.deleteItem(item.id); repo.checklists.touch(checklistId) }
                }) { Text("Apagar item", color = MaterialTheme.colorScheme.error) }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Apagar check-list?") },
            text = { Text("\"${checklist?.name ?: ""}\" e todos os itens dele serão apagados.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { repo.checklists.delete(checklistId) }
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/** Move um item dentro de uma seção (a fazer ou feito), mantendo a outra seção como está. */
private fun moveWithin(all: List<ChecklistItem>, section: List<ChecklistItem>, from: Int, to: Int): List<ChecklistItem> {
    val moved = section.toMutableList().apply { add(to, removeAt(from)) }
    val ids = section.map { it.id }.toSet()
    val others = all.filter { it.id !in ids }
    return if (section.firstOrNull()?.done == true) others + moved else moved + others
}

/** Itens que podem ser reordenados arrastando pela alça ⋮⋮. */
@Composable
private fun ReorderableItems(
    list: List<ChecklistItem>,
    draggingId: Long?,
    onDragState: (Long?) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDrop: () -> Unit,
    onToggle: (ChecklistItem) -> Unit,
    onEdit: (ChecklistItem) -> Unit,
) {
    val current by rememberUpdatedState(list)
    val heights = remember { mutableStateMapOf<Long, Int>() }
    var dragY by remember { mutableFloatStateOf(0f) }
    val gapPx = with(LocalDensity.current) { 8.dp.toPx() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { item ->
            key(item.id) {
                val dragging = draggingId == item.id
                Box(
                    Modifier
                        .onSizeChanged { heights[item.id] = it.height }
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragging) dragY else 0f
                            shadowElevation = if (dragging) 12f else 0f
                            scaleX = if (dragging) 1.02f else 1f
                            scaleY = if (dragging) 1.02f else 1f
                        }
                ) {
                    ChecklistRow(
                        item = item,
                        onToggle = { onToggle(item) },
                        onEdit = { onEdit(item) },
                        handle = Modifier.pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = { onDragState(item.id); dragY = 0f },
                                onDragEnd = { onDragState(null); dragY = 0f; onDrop() },
                                onDragCancel = { onDragState(null); dragY = 0f; onDrop() },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragY += amount.y
                                    val idx = current.indexOfFirst { it.id == item.id }
                                    if (idx >= 0 && dragY > 0 && idx < current.lastIndex) {
                                        val step = (heights[current[idx + 1].id] ?: 0) + gapPx
                                        if (dragY > step / 2) { onMove(idx, idx + 1); dragY -= step }
                                    } else if (idx > 0 && dragY < 0) {
                                        val step = (heights[current[idx - 1].id] ?: 0) + gapPx
                                        if (dragY < -step / 2) { onMove(idx, idx - 1); dragY += step }
                                    }
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(item: ChecklistItem, onToggle: () -> Unit, onEdit: () -> Unit, handle: Modifier) {
    val box = MaterialTheme.colorScheme.secondary
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.done) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // quadrado de marcar (área de toque grande)
            Box(
                Modifier
                    .clickable(onClick = onToggle)
                    .padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            ) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .then(
                            if (item.done) Modifier.background(box)
                            else Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(7.dp))
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.done) Icon(Icons.Default.Check, "Feito", tint = MaterialTheme.colorScheme.onSecondary, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                item.text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (item.done) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEdit)
                    .padding(vertical = 14.dp),
            )
            Box(handle.padding(horizontal = 12.dp, vertical = 14.dp)) {
                Icon(Icons.Default.DragIndicator, "Arrastar para mudar a ordem", tint = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
