package com.pattywagon.dekudeals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A sheet with a title bar (Back when [back] is set, Done to close) and the page's loading line. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(page: SitePage, title: String, full: Boolean = false, back: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = full)
    ModalBottomSheet(onDismissRequest = { page.panel = null }, sheetState = state) {
        Column(Modifier.navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp)) {
                if (back != null) {
                    BackHandler(onBack = back)
                    IconButton(onClick = back, modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.align(Alignment.Center))
                TextButton(onClick = { page.panel = null }, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text("Done", color = Theme.blue, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(Modifier.fillMaxWidth().height(2.dp)) {
                if (page.loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Theme.blue, trackColor = Color.Transparent)
            }
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChoiceRow(title: String, checked: Boolean = false, chevron: Boolean = false, detail: String? = null,
                      color: Color = MaterialTheme.colorScheme.onSurface, trailing: (@Composable () -> Unit)? = null,
                      held: (() -> Unit)? = null, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickable(onLongClickLabel = if (held == null) null else "Rename or delete", onLongClick = held, onClick = action).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 17.sp, color = color, modifier = Modifier.weight(1f))
        if (detail != null) {
            Text(detail, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).widthIn(max = 180.dp))
        }
        if (checked) Icon(Icons.Filled.Check, null, tint = Theme.blue, modifier = Modifier.padding(start = 8.dp).size(20.dp))
        trailing?.invoke()
        if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
    }
}

/** Rows in one rounded group, with lines between them. */
@Composable
private fun Rows(count: Int, row: @Composable (Int) -> Unit) {
    Group {
        for (i in 0 until count) {
            if (i > 0) HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp)
            row(i)
        }
    }
}

/** The sorts a list page offers, with a check on the current one. */
@Composable
fun SortSheet(page: SitePage) {
    val sorts = page.controls?.sorts.orEmpty()
    Sheet(page, "Sort by") {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            item {
                Rows(sorts.size) { i -> ChoiceRow(sorts[i].title, checked = sorts[i].active) { page.go(sorts[i].href, closing = true) } }
            }
        }
    }
}

/** All / Digital / Physical, from the site's own format button. */
@Composable
fun FormatSheet(page: SitePage) {
    Sheet(page, "Format") {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Rows(Format.entries.size) { i ->
                val format = Format.entries[i]
                ChoiceRow(format.title, checked = FormatUrl.format(page.url) == format) { page.choose(format); page.panel = null }
            }
        }
    }
}

private const val FORMAT_ROW = "app.format"

/**
 * The filters on a list page: the ones in use (tap to remove), then each group of choices, with the app's
 * Digital / Physical choice under Platform. A group the site offers both as choices and as typed values (price,
 * rating) is one row. The sheet stays open while filters change, until it is swiped away or Done is tapped.
 */
@Composable
fun FiltersSheet(page: SitePage, saved: GenreSets, savedFilters: SavedFilters) {
    var path by remember { mutableStateOf<String?>(null) }
    val shown = path
    val format = FormatUrl.format(page.url)
    val fieldFacets = page.fieldFacets
    val filtersState = rememberLazyListState()
    Sheet(page, if (shown == null) "Filters" else if (shown == FORMAT_ROW) "Format" else shown, full = true,
        back = if (shown == null) null else ({ path = null })) {
        // The sheet keeps its height as it moves between the list and a group's choices.
        // Each group starts at its top; the list of filters keeps its place.
        LazyColumn(Modifier.fillMaxHeight(0.9f), state = if (shown == null) filtersState else remember(shown) { LazyListState() }, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (shown == null) {
                val chips = page.chips
                val chosen = format?.takeIf { it.inUse }
                item { SavedFilterRows(page, savedFilters, chosen) }
                if (chips.isNotEmpty() || chosen != null) {
                    item { GroupHeader("In use") }
                    item {
                        val inUse = mutableListOf<Pair<String, () -> Unit>>()
                        if (chosen != null) inUse.add("Format: ${chosen.title}" to { page.choose(Format.ALL) })
                        chips.forEach { chip ->
                            val value = chosenTitles(page, chip.label) ?: chip.value
                            inUse.add("${chip.label}: $value" to { page.go(chip.href) })
                        }
                        Rows(inUse.size + 1) { i ->
                            if (i < inUse.size) {
                                ChoiceRow(inUse[i].first, trailing = {
                                    Icon(Icons.Filled.Cancel, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), modifier = Modifier.size(20.dp))
                                }) { inUse[i].second() }
                            } else {
                                ChoiceRow("Clear all filters", color = Color(0xFFE5484D)) { page.clearFilters() }
                            }
                        }
                    }
                }
                item { GroupHeader("Filters") }
                item {
                    val rows = page.facetRows
                    val formatAt = if (format == null) -1 else rows.indexOfFirst { it.first.title == "Platform" }.let { if (it < 0) 0 else it + 1 }
                    val entries = mutableListOf<@Composable () -> Unit>()
                    val formatRow: @Composable () -> Unit = {
                        ChoiceRow("Format", chevron = true, detail = format?.takeIf { it.inUse }?.title) { path = FORMAT_ROW }
                    }
                    rows.forEachIndexed { index, (facet, current) ->
                        if (index == formatAt) entries.add(formatRow)
                        val detail = chosenTitles(page, facet.title) ?: current?.value
                        entries.add { ChoiceRow(facet.title, chevron = true, detail = detail) { path = facet.title } }
                    }
                    if (formatAt == rows.size) entries.add(formatRow)
                    fieldFacets.filter { facet -> rows.none { it.first.title == facet.title } }.forEach { facet ->
                        entries.add { ChoiceRow(facet.title, chevron = true) { path = facet.title } }
                    }
                    Rows(entries.size) { entries[it]() }
                }
            } else if (shown == FORMAT_ROW) {
                item {
                    val options = listOf(Format.DIGITAL, Format.PHYSICAL)
                    Rows(options.size) { i ->
                        ChoiceRow(options[i].title, checked = format == options[i]) { page.choose(options[i]); path = null }
                    }
                }
            } else if (MULTI_KEYS[shown] != null && page.facetRows.firstOrNull { it.first.title == shown }?.first?.items?.any { it.key == MULTI_KEYS[shown] } == true) {
                // Several platforms (or stores, or genres) can be chosen at once; the sheet stays on the list while they are.
                val key = MULTI_KEYS.getValue(shown)
                val items = page.facetRows.first { it.first.title == shown }.first.items.filter { it.key == key }
                val chosen = page.values(key)
                val values = items.mapNotNull { it.value }
                if (key == GENRE_KEY) item { SavedGenres(page, saved, items, chosen) }
                item {
                    Rows(items.size) { i ->
                        val item = items[i]
                        val on = item.value in chosen
                        ChoiceRow(item.title, checked = on) {
                            val value = item.value ?: return@ChoiceRow
                            page.setValues(values.filter { if (it == value) !on else it in chosen }, key)
                        }
                    }
                }
            } else {
                val row = page.facetRows.firstOrNull { it.first.title == shown }
                val fields = fieldFacets.firstOrNull { it.title == shown }
                if (row != null) {
                    val (facet, current) = row
                    item {
                        val any = if (current != null) 1 else 0
                        if (facet.items.size + any > 0) Rows(facet.items.size + any) { i ->
                            if (i < any) {
                                ChoiceRow("Any") { page.go(current!!.href); path = null }
                            } else {
                                val item = facet.items[i - any]
                                ChoiceRow(item.title, checked = current?.value == item.title) {
                                    val key = item.key
                                    val value = item.value
                                    if (key != null && value != null) page.setFilter(key, value, fields?.fields.orEmpty().map { it.name }) else page.go(item.href)
                                    path = null
                                }
                            }
                        }
                    }
                }
                if (fields != null) {
                    if (row != null && row.first.items.isNotEmpty()) item { GroupHeader("Custom") } else item { Box(Modifier.height(8.dp)) }
                    item { FieldRows(page, fields) { path = null } }
                }
                if (row == null && fields == null) item {
                    Column(Modifier.fillMaxWidth().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Nothing to choose here", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text("This list no longer has choices for $shown.", fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

/**
 * The saved filters: a tap uses one in place of the filters in use, or clears it; its menu (or holding it) makes it the
 * default, renames or deletes it. Always there, like the saved genres.
 */
@Composable
private fun SavedFilterRows(page: SitePage, saved: SavedFilters, format: Format?) {
    val all = saved.all
    val shown = all.filter { page.shows(it) }
    val exact = shown.filter { page.hasSortOf(it) }
    val canSave = page.filtersInUse.isNotEmpty() && shown.none { it.sort == page.chosenSort }
    var saving by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SavedFilter?>(null) }
    var menu by remember { mutableStateOf<String?>(null) }
    val faint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    Column {
        GroupHeader("Saved")
        Rows(all.size + 1) { i ->
            if (i < all.size) {
                val item = all[i]
                // One that differs only in its sort is checked too, unless another matches entirely.
                val on = item in exact || (exact.isEmpty() && item in shown)
                ChoiceRow(item.name, checked = on, detail = if (item.isDefault) "Default" else null, held = { menu = item.name }, trailing = {
                    Box {
                        IconButton(onClick = { menu = item.name }, modifier = Modifier.padding(start = 8.dp).size(24.dp)) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${item.name}", tint = faint)
                        }
                        DropdownMenu(menu == item.name, onDismissRequest = { menu = null }) {
                            DropdownMenuItem(text = { Text(if (item.isDefault) "Stop using as default" else "Use as default") },
                                onClick = { menu = null; saved.setDefault(if (item.isDefault) null else item) })
                            DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = null; renaming = item })
                            DropdownMenuItem(text = { Text("Delete", color = Color(0xFFE5484D)) }, onClick = { menu = null; saved.remove(item) })
                        }
                    }
                }) { if (item in exact) page.clearFilters() else page.apply(item) }
            } else {
                val color = if (canSave) Theme.blue else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                ChoiceRow("Save these filters", color = color,
                    trailing = { Icon(Icons.Filled.Add, null, tint = color, modifier = Modifier.size(20.dp)) }) { if (canSave) saving = true }
            }
        }
        val note = if (all.isEmpty()) "Choose filters below, then save them to use again with one tap."
            else if (saved.standard != null) "Lists opened from Browse start with the default." else null
        if (note != null) Text(note, fontSize = 13.sp, color = faint, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
    }
    if (saving) NameDialog("Save filters", "Save",
        (listOfNotNull(format?.title) + page.chips.map { chosenTitles(page, it.label) ?: it.value }).joinToString(", "),
        "A saved filter with the same name is replaced.", close = { saving = false }) { saved.save(it, page.filtersInUse, page.chosenSort) }
    renaming?.let { item -> NameDialog("Rename", "Rename", item.name, null, close = { renaming = null }) { saved.rename(item.name, it) } }
}

/**
 * The saved genre sets, above the genres: a tap chooses one (or clears it), holding one renames or deletes it. Always
 * there, so the genres don't move as they are chosen; saving waits for two or more that aren't a set yet.
 */
@Composable
private fun SavedGenres(page: SitePage, saved: GenreSets, items: List<ListControls.Choice>, chosen: List<String>) {
    val values = items.mapNotNull { it.value }
    val sets = saved.sets
    val unsaved = chosen.size > 1 && sets.none { it.isChosen(chosen, values) }
    var saving by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<GenreSet?>(null) }
    var menu by remember { mutableStateOf<GenreSet?>(null) }
    Column {
        GroupHeader("Saved")
        Rows(sets.size + 1) { i ->
            if (i < sets.size) {
                val set = sets[i]
                val on = set.isChosen(chosen, values)
                val genres = set.genres(values)
                Box {
                    ChoiceRow(set.name, checked = on, held = { menu = set },
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (genres.isEmpty()) 0.38f else 1f)) {
                        if (genres.isNotEmpty()) page.setValues(if (on) emptyList() else genres, GENRE_KEY)
                    }
                    DropdownMenu(menu == set, onDismissRequest = { menu = null }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = null; renaming = set })
                        DropdownMenuItem(text = { Text("Delete", color = Color(0xFFE5484D)) }, onClick = { menu = null; saved.remove(set) })
                    }
                }
            } else {
                val color = if (unsaved) Theme.blue else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                ChoiceRow("Save this selection", color = color,
                    trailing = { Icon(Icons.Filled.Add, null, tint = color, modifier = Modifier.size(20.dp)) }) { if (unsaved) saving = true }
            }
        }
        if (sets.isEmpty()) Text("Choose two or more genres to save them together.", fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), modifier = Modifier.padding(start = 16.dp, top = 6.dp))
        GroupHeader("Genres")
    }
    if (saving) NameDialog("Save genres", "Save", items.filter { it.value in chosen }.joinToString(", ") { it.title },
        "A saved set with the same name is replaced.", close = { saving = false }) { saved.save(it, chosen) }
    renaming?.let { set -> NameDialog("Rename", "Rename", set.name, null, close = { renaming = null }) { saved.rename(set.name, it) } }
}

/** Asks for a name, starting from [start]. */
@Composable
private fun NameDialog(title: String, button: String, start: String, note: String?, close: () -> Unit, done: (String) -> Unit) {
    var name by remember { mutableStateOf(start) }
    AlertDialog(onDismissRequest = close, title = { Text(title) },
        text = {
            Column {
                if (note != null) Text(note, modifier = Modifier.padding(bottom = 12.dp))
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { done(name); close() }, enabled = name.isNotBlank()) { Text(button) } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}

/** A facet's typed values (price range, minimum rating) and its Apply button. */
@Composable
private fun FieldRows(page: SitePage, facet: ListControls.Facet, applied: () -> Unit) {
    val values = remember(facet.title) { mutableStateMapOf<String, String>().apply { putAll(page.fieldValues(facet)) } }
    Group {
        Column(Modifier.padding(16.dp)) {
            facet.fields.forEach { field ->
                OutlinedTextField(values[field.name] ?: "", { values[field.name] = it }, singleLine = true,
                    placeholder = { Text(field.placeholder.ifEmpty { facet.title }) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
            }
            val empty = values.values.all { it.isBlank() }
            TextButton(onClick = { page.setFields(facet, values.toMap()); applied() }, enabled = !empty) {
                Text("Apply", color = if (empty) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else Theme.blue, fontSize = 17.sp)
            }
        }
    }
}

/** The names chosen in a group that takes several (Platform, Store, Genre), when there is the group to name them from. */
private fun chosenTitles(page: SitePage, title: String): String? {
    val key = MULTI_KEYS[title] ?: return null
    val facet = page.facetRows.firstOrNull { it.first.title == title }?.first ?: return null
    val chosen = page.values(key).toSet()
    val titles = facet.items.filter { it.key == key && it.value in chosen }.map { it.title }
    return if (titles.isEmpty()) null else titles.joinToString(", ")
}
