package com.pattywagon.dekudeals

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun DekuApp(pages: TabPages, history: SearchHistory) {
    var selected by rememberSaveable { mutableStateOf(SiteTab.BROWSE) }
    val page = pages.page(selected)
    LaunchedEffect(selected) { page.start() }
    BackHandler(enabled = page.canGoBack) { page.web.goBack() }

    Scaffold(
        bottomBar = {
            NavigationBar {
                SiteTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selected,
                        onClick = {
                            // Tapping the tab you are already on goes back to that section's first page.
                            if (tab == selected) pages.page(tab).goToRoot() else selected = tab
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.title, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SitePageView(page, pages, history)
        }
    }
}

private val SiteTab.icon
    get() = when (this) {
        SiteTab.BROWSE -> Icons.Filled.Home
        SiteTab.SEARCH -> Icons.Filled.Search
        SiteTab.WISHLIST -> Icons.Filled.Notifications
        SiteTab.COLLECTION -> Icons.Filled.List
        SiteTab.ACCOUNT -> Icons.Filled.AccountCircle
    }

@Composable
private fun SitePageView(page: SitePage, pages: TabPages, history: SearchHistory) {
    val url = page.url
    val showsFilters = url?.let { ListingUrl.usesFormat(it) } ?: page.tab.usesFormat
    val showsStores = url?.let { ListingUrl.isListing(it) } ?: page.tab.usesFormat

    Column(Modifier.fillMaxSize().imePadding()) {
        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.statusBarsPadding()) {
                if (showsFilters) FilterBar(pages, page.tab, showsStores)
                if (page.isLoading) {
                    LinearProgressIndicator(progress = { page.progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(page.tab) {
                AndroidView(
                    factory = { page.root.also { (it.parent as? ViewGroup)?.removeView(it) } },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            page.error?.let { ErrorCard(it) { page.reload() } }
        }
        if (page.tab == SiteTab.SEARCH) SearchBar(page, history)
    }
}

@Composable
private fun FilterBar(pages: TabPages, tab: SiteTab, showsStores: Boolean) {
    val filters = pages.filters(tab)
    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            Format.entries.forEachIndexed { i, format ->
                SegmentedButton(
                    selected = filters.format == format,
                    onClick = { pages.setFormat(tab, format) },
                    shape = SegmentedButtonDefaults.itemShape(i, Format.entries.size),
                    icon = {},
                ) { Text(format.title, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
            }
        }
        if (showsStores) {
            Spacer(Modifier.size(8.dp))
            StoreMenu(pages, tab)
        }
    }
}

@Composable
private fun StoreMenu(pages: TabPages, tab: SiteTab) {
    val filters = pages.filters(tab)
    var open by remember { mutableStateOf(false) }
    val label = when (filters.stores.size) {
        0 -> "Store"
        1 -> Stores.store(filters.stores.first())?.name ?: "Store"
        else -> "${filters.stores.size} stores"
    }
    Box {
        OutlinedButton(
            onClick = { open = true },
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.widthIn(max = 120.dp),
        ) {
            Icon(Icons.Filled.ShoppingCart, contentDescription = "Stores", modifier = Modifier.size(18.dp))
            // With no store chosen the icon alone says enough and leaves room for the format control.
            if (filters.stores.isNotEmpty()) {
                Spacer(Modifier.size(6.dp))
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            }
        }
        // Stays open while toggling. Every row reserves the checkmark column, so names don't shift.
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CheckRow("Any store", filters.stores.isEmpty()) { pages.setStores(tab, emptySet()) }
            HorizontalDivider()
            Stores.selling(filters.format).forEach { store ->
                CheckRow(store.name, store.key in filters.stores) { pages.toggleStore(tab, store.key) }
            }
        }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        leadingIcon = {
            if (checked) Icon(Icons.Filled.Check, contentDescription = "Selected") else Spacer(Modifier.size(24.dp))
        },
    )
}

/** Search box at the bottom of the Search tab, above the tab bar, with recent searches above it. */
@Composable
private fun SearchBar(page: SitePage, history: SearchHistory) {
    var query by rememberSaveable { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    LaunchedEffect(page.url) {
        page.url?.let { ListingUrl.searchTerm(it) }?.let { if (it != query) query = it }
    }
    fun run(term: String) {
        val t = term.trim()
        if (t.isEmpty()) return
        history.add(t)
        query = t
        focus.clearFocus()
        page.load(ListingUrl.search(t, Config.ORIGIN))
    }

    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column {
            val matches = history.matches(query)
            if (focused && matches.isNotEmpty()) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    matches.take(8).forEach { term ->
                        Row(
                            Modifier.fillMaxWidth().clickable { run(term) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.size(12.dp))
                            Text(term, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { history.remove(term) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove $term", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    TextButton(onClick = { history.clear() }) {
                        Text("Clear search history", color = MaterialTheme.colorScheme.error)
                    }
                }
                HorizontalDivider()
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search games") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Clear") }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { run(query) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
    }
}

@Composable
private fun ErrorCard(message: String, retry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, modifier = Modifier.padding(24.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Couldn't load Deku Deals", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(8.dp))
                Text(message, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.size(12.dp))
                Button(onClick = retry) { Text("Try again") }
            }
        }
    }
}
