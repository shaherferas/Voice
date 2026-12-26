@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package voice.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import voice.core.ui.R as UiR

private val Ink = Color(0xFF132D36)
private val Teal = Color(0xFF006B63)
private val Mist = Color(0xFFBCE8DD)
private val Gold = Color(0xFFFFD296)

@Composable
internal fun IntellectualTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF89D9C6), onPrimary = Color(0xFF00382E),
        primaryContainer = Color(0xFF124C42), onPrimaryContainer = Color(0xFFB8F4E3),
        secondaryContainer = Color(0xFF293F43), onSecondaryContainer = Color(0xFFDCEDEA),
        tertiaryContainer = Color(0xFF503B25), onTertiaryContainer = Color(0xFFFFD9AB),
        background = Color(0xFF101A1C), onBackground = Color(0xFFE7EFEC),
        surface = Color(0xFF101A1C), onSurface = Color(0xFFE7EFEC),
        surfaceVariant = Color(0xFF304347), onSurfaceVariant = Color(0xFFB8CAC7),
        surfaceContainerLow = Color(0xFF172326), surfaceContainer = Color(0xFF1E2C2E),
        surfaceContainerHigh = Color(0xFF273538), surfaceContainerHighest = Color(0xFF324246),
        outline = Color(0xFF81958F), outlineVariant = Color(0xFF3B4D4C),
    ) else lightColorScheme(
        primary = Teal, onPrimary = Color.White,
        primaryContainer = Color(0xFFC9EBE0), onPrimaryContainer = Color(0xFF003C34),
        secondaryContainer = Color(0xFFE4EBE9), onSecondaryContainer = Ink,
        tertiaryContainer = Color(0xFFFFE7C8), onTertiaryContainer = Color(0xFF6D4821),
        background = Color(0xFFF5F6F1), onBackground = Ink,
        surface = Color(0xFFF5F6F1), onSurface = Ink,
        surfaceVariant = Color(0xFFE7ECE6), onSurfaceVariant = Color(0xFF50645F),
        surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFEEF1EB),
        surfaceContainerHigh = Color(0xFFE5EAE4), surfaceContainerHighest = Color(0xFFDCE4DB),
        outline = Color(0xFF778882), outlineVariant = Color(0xFFD2DBD5),
    )
    MaterialTheme(colorScheme = colors, content = content)
}

private data class HubDestination(val route: String, val label: String, val icon: Int)
private val destinations = listOf(
    HubDestination("Today", "Today", UiR.drawable.ic_auto_awesome),
    HubDestination("Library", "Library", UiR.drawable.ic_library_books),
    HubDestination("Courses", "Courses", UiR.drawable.ic_laptop_mac),
    HubDestination("Review", "Review", UiR.drawable.ic_collections_bookmark),
    HubDestination("More", "More", UiR.drawable.ic_settings),
)
private data class EditRequest(val kind: String, val record: HubRecord? = null)

@Composable
internal fun LearningDashboard(
    library: List<HubBook>,
    rows: List<HubRecord>,
    loadingBooks: Boolean,
    bookError: Boolean,
    vaultStatus: String,
    vaultConnected: Boolean,
    syncing: Boolean,
    themeMode: String,
    changeTheme: (String) -> Unit,
    message: String?,
    clearMessage: () -> Unit,
    importCount: Int?,
    cancelImport: () -> Unit,
    confirmImport: () -> Unit,
    refresh: () -> Unit,
    openLibrary: () -> Unit,
    openBook: (String) -> Unit,
    openReader: () -> Unit,
    openUrl: (String) -> Unit,
    save: (HubDraft) -> Unit,
    delete: (String) -> Unit,
    review: (String, Boolean) -> Unit,
    selectVault: () -> Unit,
    sync: () -> Unit,
    disconnect: () -> Unit,
    exportBackup: () -> Unit,
    importBackup: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf("Today") }
    var editor by remember { mutableStateOf<EditRequest?>(null) }
    var deleting by remember { mutableStateOf<HubRecord?>(null) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    val host = remember { SnackbarHostState() }
    val title = when(page) {
        "Today" -> "IntellectualHub"
        "More" -> "Your space"
        "Skills" -> "Skills & study"
        "Connect" -> "Connections"
        else -> page
    }

    LaunchedEffect(message) {
        if (message != null) {
            host.showSnackbar(message)
            clearMessage()
        }
    }
    BackHandler(page != "Today") { page = if (page == "Skills" || page == "Connect") "More" else "Today" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(host) },
        topBar = {
            TopAppBar(
                title = {
                    Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    if (page == "Skills" || page == "Connect") {
                        IconButton(onClick = { page = "More" }) { HubIcon(UiR.drawable.ic_arrow_back, "Back") }
                    }
                },
                actions = {
                    if (page == "Today" || page == "Library") {
                        IconButton(onClick = refresh) { HubIcon(UiR.drawable.ic_sync, "Refresh library") }
                    }
                    if (page != "Connect") {
                        IconButton(onClick = { page = "Connect" }) {
                            HubIcon(if (vaultConnected) UiR.drawable.ic_cloud_done else UiR.drawable.ic_cloud_off, "Vault connection")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                destinations.forEach { destination ->
                    val selected = page == destination.route ||
                        (destination.route == "More" && page in setOf("Skills", "Connect"))
                    NavigationBarItem(
                        selected = selected,
                        onClick = { page = destination.route },
                        icon = { HubIcon(destination.icon, null) },
                        label = { Text(destination.label, maxLines = 1) },
                        alwaysShowLabel = true,
                    )
                }
            }
        },
        floatingActionButton = {
            val kind = when (page) { "Courses" -> "course"; "Review" -> "flashcard"; "Skills" -> "skill"; else -> null }
            if (kind != null) {
                ExtendedFloatingActionButton(
                    onClick = { editor = EditRequest(kind) },
                    icon = { HubIcon(UiR.drawable.ic_add, null) },
                    text = { Text(when(kind) { "course" -> "Course"; "flashcard" -> "Flashcard"; else -> "Skill" }) },
                )
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            key(page) {
                when (page) {
                    "Today" -> TodayPage(library, rows, loadingBooks, bookError, refresh, openLibrary, openBook, openReader,
                        courses = { page = "Courses" }, review = { page = "Review" },
                        study = { editor = EditRequest("study") }, skills = { page = "Skills" })
                    "Library" -> LibraryPage(library, loadingBooks, bookError, refresh, openLibrary, openBook, openReader)
                    "Courses" -> CoursesPage(rows.filter { it.kind == "course" }, openUrl,
                        add = { editor = EditRequest("course") }, edit = { editor = EditRequest("course", it) })
                    "Review" -> ReviewPage(rows.filter { it.kind == "flashcard" }, review,
                        add = { editor = EditRequest("flashcard") }, edit = { editor = EditRequest("flashcard", it) })
                    "Skills" -> SkillsPage(rows.filter { it.kind in setOf("skill", "study") },
                        add = { editor = EditRequest(it) }, edit = { editor = EditRequest(it.kind, it) })
                    "Connect" -> ConnectPage(vaultStatus, vaultConnected, syncing, selectVault, sync,
                        disconnect = { confirmDisconnect = true }, exportBackup = exportBackup, importBackup = importBackup)
                    else -> MorePage(rows, vaultConnected, themeMode, changeTheme,
                        skills = { page = "Skills" }, connection = { page = "Connect" }, study = { editor = EditRequest("study") })
                }
            }
        }
    }
    editor?.let { request ->
        RecordEditor(request, dismiss = { editor = null }, save = { draft -> save(draft); editor = null },
            delete = { request.record?.let { deleting = it }; editor = null })
    }
    deleting?.let { record ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete " + record.kind + "?") },
            text = { Text(record.title + " will be removed from IntellectualHub.") },
            confirmButton = { TextButton(onClick = { delete(record.id); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect Obsidian?") },
            text = { Text("IntellectualHub will stop publishing to this vault. Your existing learning records and exported files stay unchanged.") },
            confirmButton = { TextButton(onClick = { disconnect(); confirmDisconnect = false }) { Text("Disconnect") } },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") } },
        )
    }
    if (importCount != null) {
        AlertDialog(
            onDismissRequest = cancelImport,
            title = { Text("Import learning backup?") },
            text = { Text("Found " + importCount + " records. New IDs will be added; existing records won't be overwritten.") },
            confirmButton = { Button(onClick = confirmImport) { Text("Merge") } },
            dismissButton = { TextButton(onClick = cancelImport) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HubIcon(id: Int, description: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Icon(painter = painterResource(id), contentDescription = description, modifier = modifier, tint = tint)
}

@Composable
private fun PageList(extraBottom: Boolean = false, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = if (extraBottom) 94.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun SectionTitle(title: String, detail: String? = null, action: (() -> Unit)? = null, actionLabel: String = "View all") {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) TextButton(onClick = action) { Text(actionLabel) }
    }
}

@Composable
private fun Tile(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun IconTile(icon: Int, background: Color, tint: Color = MaterialTheme.colorScheme.onPrimaryContainer, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(background), contentAlignment = Alignment.Center) {
        HubIcon(icon, null, Modifier.size(24.dp), tint)
    }
}

@Composable
private fun StatTile(value: String, label: String, icon: Int, modifier: Modifier, action: () -> Unit) {
    Card(
        onClick = action,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HubIcon(icon, null, Modifier.size(22.dp), MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
private fun BookCover(book: HubBook?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        HubIcon(UiR.drawable.ic_headphones, null, Modifier.size(32.dp), MaterialTheme.colorScheme.onPrimaryContainer)
        if (book?.cover != null) {
            AsyncImage(model = book.cover, contentDescription = "Cover of " + book.title,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun Hero(book: HubBook?, openLibrary: () -> Unit, openBook: (String) -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Ink, Color(0xFF175A55))))
            .padding(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                    HubIcon(UiR.drawable.ic_headphones, null, Modifier.size(19.dp), Mist)
                }
                Text(if (book == null) "Audiobook library" else "Continue listening",
                    color = Mist, style = MaterialTheme.typography.labelLarge)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(book?.title ?: "Make time for learning",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (book == null) "Import an audiobook and begin your next listening session."
                        else book.author.ifBlank { "Audiobook" },
                        color = Color(0xFFCDE5DF), style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                BookCover(book, Modifier.width(78.dp).height(104.dp))
            }
            if (book != null) {
                LinearProgressIndicator(
                    progress = { book.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
                    color = Mist, trackColor = Color.White.copy(alpha = .2f),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(book.progress.toString() + "% complete", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Text(if (book.finished) "Finished" else durationLabel((book.totalMinutes - book.positionMinutes).coerceAtLeast(0)) + " left",
                        color = Mist, style = MaterialTheme.typography.labelMedium)
                }
            }
            Button(
                onClick = { if (book == null) openLibrary() else openBook(book.id) },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink),
                modifier = Modifier.fillMaxWidth(),
            ) {
                HubIcon(if (book == null) UiR.drawable.ic_library_books else UiR.drawable.ic_play_arrow, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (book == null) "Open audiobook library" else "Open player", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ActionTile(title: String, subtitle: String, icon: Int, action: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = action, modifier = modifier, shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IconTile(icon, MaterialTheme.colorScheme.primaryContainer)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HubIcon(UiR.drawable.ic_arrow_forward, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
        }
    }
}

private fun durationLabel(minutes: Long): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h == 0L) m.toString() + " min" else if (m == 0L) h.toString() + "h" else h.toString() + "h " + m + "m"
}

@Composable
private fun TodayPage(
    library: List<HubBook>, rows: List<HubRecord>, loading: Boolean, error: Boolean,
    refresh: () -> Unit, openLibrary: () -> Unit, openBook: (String) -> Unit, openReader: () -> Unit,
    courses: () -> Unit, review: () -> Unit, study: () -> Unit, skills: () -> Unit,
) {
    val today = LocalDate.now()
    val studyRows = rows.filter { it.kind == "study" }
    val minutesToday = studyRows.filter { it.studyDay == today }.sumOf { it.minutes }
    val activeCourses = rows.count { it.kind == "course" && it.progress < 100 }
    val cards = rows.count { it.kind == "flashcard" && !it.known }
    val recent = library.firstOrNull { it.started && !it.finished }
        ?: library.firstOrNull { !it.finished }
        ?: library.firstOrNull()
    PageList {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(today.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Text("Your learning day", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error) item { TextButton(onClick = refresh) { Text("Could not load audiobook library · Retry") } }
        item { Hero(recent, openLibrary, openBook) }
        item { SectionTitle("Today's overview") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                StatTile(minutesToday.toString(), "Study minutes", UiR.drawable.ic_schedule, Modifier.weight(1f), study)
                StatTile(activeCourses.toString(), "Active courses", UiR.drawable.ic_laptop_mac, Modifier.weight(1f), courses)
                StatTile(cards.toString(), "To review", UiR.drawable.ic_collections_bookmark, Modifier.weight(1f), review)
            }
        }
        item { StudyChart(studyRows, today, study) }
        item { SectionTitle("Your learning tools") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionTile("Read", "EPUB & PDF", UiR.drawable.ic_library_books, openReader, Modifier.weight(1f))
                ActionTile("Grow skills", "Track your practice", UiR.drawable.ic_analytics, skills, Modifier.weight(1f))
            }
        }
        val current = rows.filter { it.kind == "course" && it.progress < 100 }.take(3)
        if (current.isNotEmpty()) {
            item { SectionTitle("In progress", action = courses) }
            items(current, key = { it.id }) { record ->
                Tile {
                    Text(record.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HubProgress(record.progress)
                    TextButton(onClick = courses) { Text("View courses") }
                }
            }
        }
    }
}

@Composable
private fun StudyChart(studyRows: List<HubRecord>, today: LocalDate, log: () -> Unit) {
    val dates = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val mins = dates.map { day -> studyRows.filter { it.studyDay == day }.sumOf { it.minutes } }
    val max = (mins.maxOrNull() ?: 0).coerceAtLeast(1)
    Tile {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Study activity", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Past 7 days", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Text(durationLabel(mins.sum().toLong()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.Bottom) {
            dates.forEachIndexed { index, date ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.BottomCenter) {
                        if (mins[index] > 0) {
                            Box(Modifier.fillMaxWidth().height((74f * mins[index] / max).coerceAtLeast(5f).dp)
                                .clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.primary))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(date.format(DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault())),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (mins.sum() == 0) Text("Log a study session to see your activity here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = log, modifier = Modifier.fillMaxWidth()) {
            HubIcon(UiR.drawable.ic_add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Log study session")
        }
    }
}

@Composable
private fun HubProgress(percent: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if(percent >= 100) "Completed" else "Progress", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(percent.toString() + "%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(progress = { percent.coerceIn(0,100) / 100f },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    }
}

@Composable
private fun SearchBox(query: String, change: (String) -> Unit, placeholder: String) {
    OutlinedTextField(
        value = query, onValueChange = change, singleLine = true,
        placeholder = { Text(placeholder) },
        leadingIcon = { HubIcon(UiR.drawable.ic_search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { change("") }) { HubIcon(UiR.drawable.ic_close, "Clear search") } },
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Filters(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(option) })
        }
    }
}

@Composable
private fun EmptyState(icon: Int, title: String, detail: String, label: String? = null, action: (() -> Unit)? = null) {
    Tile {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            IconTile(icon, MaterialTheme.colorScheme.primaryContainer)
        }
        Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (label != null && action != null) Button(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(label) }
    }
}

@Composable
private fun BookRow(book: HubBook, openBook: (String) -> Unit) {
    Card(
        onClick = { openBook(book.id) }, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            BookCover(book, Modifier.size(width = 64.dp, height = 88.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(book.author.ifBlank { "Audiobook" }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HubProgress(book.progress)
            }
            HubIcon(UiR.drawable.ic_chevron_right, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LibraryPage(library: List<HubBook>, loading: Boolean, error: Boolean, refresh: () -> Unit,
                        openLibrary: () -> Unit, openBook: (String) -> Unit, openReader: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val shown = library.filter { b ->
        (filter == "All" || (filter == "Listening" && b.started && !b.finished) || (filter == "Finished" && b.finished)) &&
            (search.isBlank() || (b.title + " " + b.author).contains(search, ignoreCase = true))
    }
    PageList {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionTile("Audiobooks", "Manage & import", UiR.drawable.ic_headphones, openLibrary, Modifier.weight(1f))
                ActionTile("ReaderHub", "Open EPUB & PDF", UiR.drawable.ic_library_books, openReader, Modifier.weight(1f))
            }
        }
        item { SectionTitle("Audiobooks", library.size.toString() + " books · " + library.count { it.finished } + " finished") }
        item { SearchBox(search, { search = it }, "Search titles or authors") }
        item { Filters(listOf("All", "Listening", "Finished"), filter) { filter = it } }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error) item { TextButton(onClick = refresh) { Text("Library unavailable · Retry") } }
        if (shown.isEmpty() && !loading) item {
            EmptyState(UiR.drawable.ic_headphones, if (library.isEmpty()) "Your audiobook shelf is empty" else "No matching audiobooks",
                if (library.isEmpty()) "Add a folder in the original Voice audiobook library." else "Try another search or filter.",
                if (library.isEmpty()) "Open library" else null, if (library.isEmpty()) openLibrary else null)
        }
        items(shown, key = { it.id }) { book -> BookRow(book, openBook) }
    }
}

@Composable
private fun CoursesPage(rows: List<HubRecord>, openUrl: (String) -> Unit, add: () -> Unit, edit: (HubRecord) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val visible = rows.filter { (search.isBlank() || it.title.contains(search, true)) &&
        (filter == "All" || (filter == "Active" && it.progress < 100) || (filter == "Finished" && it.progress == 100)) }
    PageList(true) {
        item {
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(UiR.drawable.ic_laptop_mac, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    Column(Modifier.weight(1f)) {
                        Text("Your courses", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(rows.count { it.progress == 100 }.toString() + " completed · " + rows.count { it.progress < 100 } + " active",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedButton(onClick = { openUrl("https://www.coursera.org/") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Coursera")
                    Spacer(Modifier.width(8.dp))
                    HubIcon(UiR.drawable.ic_arrow_forward, null, Modifier.size(18.dp))
                }
            }
        }
        item { SearchBox(search, { search = it }, "Search courses") }
        item { Filters(listOf("All", "Active", "Finished"), filter) { filter = it } }
        if (visible.isEmpty()) item {
            EmptyState(UiR.drawable.ic_laptop_mac, if (rows.isEmpty()) "Start a new course" else "No matching courses",
                "Add a course and track your own progress, target date and course link.", "Add course", add)
        }
        items(visible, key = { it.id }) { r ->
            Tile {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(r.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (r.dueDate.isNotBlank()) Text("Target " + r.dueDate, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { edit(r) }) { HubIcon(UiR.drawable.ic_edit, "Edit course") }
                }
                HubProgress(r.progress)
                if (r.notes.isNotBlank()) Text(r.notes, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (r.url.startsWith("https://")) Button(onClick = { openUrl(r.url) }, modifier = Modifier.fillMaxWidth()) { Text("Open course") }
            }
        }
    }
}

@Composable
private fun ReviewPage(rows: List<HubRecord>, review: (String, Boolean) -> Unit, add: () -> Unit, edit: (HubRecord) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("To review") }
    val visible = rows.filter { (search.isBlank() || (it.title + " " + it.notes).contains(search, true)) &&
        (filter == "All" || (filter == "To review" && !it.known) || (filter == "Known" && it.known)) }
    PageList(true) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(rows.count { !it.known }.toString(), "To review", UiR.drawable.ic_history, Modifier.weight(1f)) { filter = "To review" }
                StatTile(rows.count { it.known }.toString(), "Known", UiR.drawable.ic_check_circle, Modifier.weight(1f)) { filter = "Known" }
            }
        }
        item { SearchBox(search, { search = it }, "Search flashcards") }
        item { Filters(listOf("To review", "Known", "All"), filter) { filter = it } }
        if (visible.isEmpty()) item {
            EmptyState(UiR.drawable.ic_collections_bookmark, if (rows.isEmpty()) "Make your first flashcard" else "Nothing to review here",
                if (rows.isEmpty()) "Create a question and answer to practice active recall." else "Change the filter or add a new card.",
                "Add flashcard", add)
        }
        items(visible, key = { it.id }) { r -> ReviewCard(r, review, edit) }
    }
}

@Composable
private fun ReviewCard(record: HubRecord, review: (String, Boolean) -> Unit, edit: (HubRecord) -> Unit) {
    var revealed by remember(record.id) { mutableStateOf(false) }
    Tile {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(UiR.drawable.ic_lightbulb, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(10.dp))
            Text(if (record.known) "Known" else "Recall practice", color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { edit(record) }) { HubIcon(UiR.drawable.ic_edit, "Edit flashcard") }
        }
        Text(record.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (!revealed) {
            Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth()) { Text("Reveal answer") }
        } else {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(17.dp)) {
                Text(record.notes.ifBlank { "No answer entered." }, modifier = Modifier.fillMaxWidth().padding(16.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { revealed = false; review(record.id, false) }, modifier = Modifier.weight(1f)) { Text("Review again") }
                Button(onClick = { revealed = false; review(record.id, true) }, modifier = Modifier.weight(1f)) { Text("Known") }
            }
        }
    }
}

@Composable
private fun SkillsPage(rows: List<HubRecord>, add: (String) -> Unit, edit: (HubRecord) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("Skills") }
    var search by rememberSaveable { mutableStateOf("") }
    val list = rows.filter { (if (filter == "Skills") it.kind == "skill" else it.kind == "study") &&
        (search.isBlank() || (it.title + " " + it.notes).contains(search, true)) }
    PageList(true) {
        item {
            SectionTitle("Your progress", "Skills and study history")
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(rows.count { it.kind == "skill" }.toString(), "Skills", UiR.drawable.ic_analytics, Modifier.weight(1f)) { filter = "Skills" }
                StatTile(durationLabel(rows.filter { it.kind == "study" }.sumOf { it.minutes }.toLong()), "Total study", UiR.drawable.ic_schedule, Modifier.weight(1f)) { filter = "Study logs" }
            }
        }
        item { Button(onClick = { add("study") }, modifier = Modifier.fillMaxWidth()) { HubIcon(UiR.drawable.ic_add, null); Spacer(Modifier.width(8.dp)); Text("Log study session") } }
        item { SearchBox(search, { search = it }, "Search skills or sessions") }
        item { Filters(listOf("Skills", "Study logs"), filter) { filter = it } }
        if (list.isEmpty()) item {
            EmptyState(UiR.drawable.ic_analytics, if (filter == "Skills") "Track a new skill" else "No study sessions",
                "Build a history of learning through practice.", if (filter == "Skills") "Add skill" else "Log session") {
                add(if (filter == "Skills") "skill" else "study")
            }
        }
        items(list, key = { it.id }) { r ->
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(if (r.kind == "skill") UiR.drawable.ic_analytics else UiR.drawable.ic_schedule, MaterialTheme.colorScheme.primaryContainer)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (r.kind == "study") Text(durationLabel(r.minutes.toLong()) + (r.studyDay?.let { " · " + it.toString() } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { edit(r) }) { HubIcon(UiR.drawable.ic_edit, "Edit") }
                }
                if (r.kind == "skill") HubProgress(r.progress)
                if (r.notes.isNotBlank()) Text(r.notes, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MenuItem(title: String, detail: String, icon: Int, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = click).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconTile(icon, MaterialTheme.colorScheme.primaryContainer)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        HubIcon(UiR.drawable.ic_chevron_right, null, Modifier.size(23.dp), MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun MorePage(rows: List<HubRecord>, connected: Boolean, themeMode: String, changeTheme: (String) -> Unit,
                     skills: () -> Unit, connection: () -> Unit, study: () -> Unit) {
    PageList {
        item { SectionTitle("Learning workspace") }
        item {
            Tile {
                MenuItem("Skills & study", rows.count { it.kind == "skill" }.toString() + " skills · study history", UiR.drawable.ic_analytics, skills)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MenuItem("Log study time", "Record a learning session", UiR.drawable.ic_schedule, study)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MenuItem("Obsidian & LifeHub", if (connected) "Vault connected" else "Connect your vault", UiR.drawable.ic_sync, connection)
            }
        }
        item {
            Tile {
                Text("Appearance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Choose the theme that suits your reading space.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (value,label) ->
                        FilterChip(selected = themeMode == value, onClick = { changeTheme(value) }, label = { Text(label) })
                    }
                }
            }
        }
        item {
            Tile {
                Text("Data & backups", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                MenuItem("Manage learning data", "Import, export, and vault sync", UiR.drawable.ic_folder, connection)
            }
        }
    }
}

@Composable
private fun ConnectPage(status: String, connected: Boolean, syncing: Boolean, selectVault: () -> Unit, sync: () -> Unit,
                        disconnect: () -> Unit, exportBackup: () -> Unit, importBackup: () -> Unit) {
    val context = LocalContext.current
    PageList {
        item {
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(if (connected) UiR.drawable.ic_cloud_done else UiR.drawable.ic_cloud_off, MaterialTheme.colorScheme.primaryContainer)
                    Column(Modifier.weight(1f)) {
                        Text("Obsidian vault", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(if (connected) "Connected" else "Not connected", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (syncing) LinearProgressIndicator(Modifier.fillMaxWidth())
                Button(onClick = if (connected) sync else selectVault, enabled = !syncing, modifier = Modifier.fillMaxWidth()) {
                    HubIcon(if (connected) UiR.drawable.ic_sync else UiR.drawable.ic_folder, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (syncing) "Syncing…" else if (connected) "Sync now" else "Choose vault")
                }
                if (connected) {
                    OutlinedButton(onClick = selectVault, modifier = Modifier.fillMaxWidth()) { Text("Change vault") }
                    TextButton(onClick = disconnect) { Text("Disconnect") }
                }
            }
        }
        item {
            Tile {
                Text("LifeHub integration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Select the same Obsidian folder in each app. Audiobooks, courses, flashcards, skills and study sessions each have readable notes and project backlinks.", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = {
                    runCatching { context.startActivity(android.content.Intent().setClassName("com.shaherferas.lifehub", "com.shaherferas.lifehub.MainActivity").putExtra("lifehub_learning_open", true)) }
                        .onFailure { android.widget.Toast.makeText(context, "Install LifeHub first", android.widget.Toast.LENGTH_SHORT).show() }
                }, modifier = Modifier.fillMaxWidth()) { Text("Open LifeHub learning & projects") }
            }
        }
        item {
            Tile {
                Text("Learning backup", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                MenuItem("Export backup", "Save learning records as JSON", UiR.drawable.ic_download, exportBackup)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MenuItem("Import backup", "Merge new records without replacing existing IDs", UiR.drawable.ic_folder, importBackup)
                Text("Audiobook files are managed by Voice and are not included in this learning backup.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Tile {
                Text("Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Only the selected vault receives your learning records and book metadata. No audiobook content or account credentials are exported.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecordEditor(request: EditRequest, dismiss: () -> Unit, save: (HubDraft) -> Unit, delete: () -> Unit) {
    val record = request.record
    val kind = request.kind
    val hasProgress = kind == "course" || kind == "skill"
    var title by remember(request) { mutableStateOf(record?.title.orEmpty()) }
    var notes by remember(request) { mutableStateOf(record?.notes.orEmpty()) }
    var progress by remember(request) { mutableStateOf((record?.progress ?: 0).toFloat()) }
    var minutes by remember(request) { mutableStateOf(record?.minutes?.takeIf { it > 0 }?.toString().orEmpty()) }
    var url by remember(request) { mutableStateOf(record?.url.orEmpty()) }
    var due by remember(request) { mutableStateOf(record?.dueDate.orEmpty()) }
    var error by remember(request) { mutableStateOf<String?>(null) }
    val label = when(kind) { "study" -> "study session"; "flashcard" -> "flashcard"; else -> kind }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text((if (record == null) "New " else "Edit ") + label) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it; error = null }, label = { Text(if (kind == "flashcard") "Question" else "Title") },
                    singleLine = kind != "flashcard", modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(if (kind == "flashcard") "Answer" else "Notes") },
                    minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
                if (hasProgress) {
                    Text("Progress · " + progress.roundToInt() + "%", fontWeight = FontWeight.SemiBold)
                    Slider(value = progress, onValueChange = { progress = it }, valueRange = 0f..100f)
                }
                if (kind == "study") OutlinedTextField(value = minutes, onValueChange = { minutes = it.filter(Char::isDigit).take(4) },
                    label = { Text("Minutes") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                if (kind == "course") {
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Course URL (optional)") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Target date (optional)") },
                        placeholder = { Text("YYYY-MM-DD") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (record != null) TextButton(onClick = delete) {
                    HubIcon(UiR.drawable.ic_delete, null, Modifier.size(18.dp), MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Delete record", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val n = minutes.toIntOrNull()
                val cleanUrl = url.trim()
                val date = due.trim()
                val invalid = when {
                    title.isBlank() -> "Enter a title or question."
                    kind == "study" && (n == null || n !in 1..1440) -> "Enter between 1 and 1440 minutes."
                    kind == "course" && cleanUrl.isNotEmpty() && runCatching {
                        val uri = android.net.Uri.parse(cleanUrl)
                        uri.scheme == "https" && !uri.host.isNullOrBlank()
                    }.getOrDefault(false).not() -> "Use a valid HTTPS link."
                    kind == "course" && date.isNotEmpty() && runCatching { LocalDate.parse(date) }.isFailure -> "Use YYYY-MM-DD for the target date."
                    else -> null
                }
                if (invalid != null) error = invalid
                else save(HubDraft(record?.id, kind, title, notes, if(hasProgress) progress.roundToInt() else null,
                    if(kind == "study") n else null, if(kind == "course") cleanUrl else "", if(kind == "course") date else ""))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}
