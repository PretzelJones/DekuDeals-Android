package com.pattywagon.dekudeals

import androidx.compose.foundation.layout.width

import androidx.compose.ui.layout.ContentScale

import androidx.activity.result.contract.ActivityResultContracts

import androidx.activity.result.PickVisualMediaRequest

import androidx.activity.compose.rememberLauncherForActivityResult

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** The site in web views, each tab under a bar with the Deku Deals logo, with the tab bar floating over the page (port of ContentView.swift). */
@Composable
fun DekuApp(app: AppState) {
    var selection by rememberSaveable { mutableStateOf(SiteTab.HOME) }
    /** Tabs opened so far; a tab's web view is made (and its page loaded) the first time it is opened. */
    val opened = remember { mutableStateListOf(selection) }
    /** The Browse tab shows its menu until a link in it is opened; tapping Browse again shows the menu. */
    var browseMenu by remember { mutableStateOf(true) }
    var showingAccount by remember { mutableStateOf(false) }
    var topBarBottom by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    /** Tapping the tab already shown goes back to its first page (Browse: back to its menu). */
    fun select(tab: SiteTab) {
        if (tab == SiteTab.BROWSE && (tab == selection || tab !in opened)) browseMenu = true
        // The Search tab opens ready to type, except on results (or a game) left there: those just show again.
        if (tab == SiteTab.SEARCH && (tab == selection || tab !in opened || app.page(tab).searchQuery == "")) app.page(tab).wantsCursor = true
        if (tab == selection && tab != SiteTab.BROWSE) app.page(tab).goToRoot()
        if (tab !in opened) opened.add(tab)
        selection = tab
    }

    val page = app.page(selection)
    // Also when switching to a tab whose bar is the same size (the bar then doesn't report its place again).
    LaunchedEffect(page, topBarBottom) { if (topBarBottom > 0.dp) page.setTopInset(topBarBottom.value) }
    LaunchedEffect(navBar) { opened.forEach { app.page(it).setBottomSafe(navBar.value) } }

    val menuShowing = selection == SiteTab.BROWSE && browseMenu
    BackHandler(enabled = !menuShowing && (page.canGoBack || selection == SiteTab.BROWSE)) {
        if (page.canGoBack) page.goBack() else browseMenu = true
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Every opened tab keeps its web view; only the selected one shows.
        for (tab in SiteTab.entries) {
            if (tab !in opened) continue
            key(tab) {
                val tabPage = app.page(tab)
                LaunchedEffect(Unit) { tabPage.setBottomSafe(navBar.value); tabPage.start() }
                Box(Modifier.fillMaxSize()) {
                    PageView(tabPage, visible = tab == selection)
                    if (tab == selection && tabPage.showsSearchBar) SearchHistoryList(tabPage, app.searchHistory, topBarBottom)
                    if (tab == SiteTab.BROWSE) {
                        // The menu stays until the chosen page is showing behind it.
                        AnimatedVisibility(browseMenu && tab == selection, enter = fadeIn(), exit = fadeOut(tween(250))) {
                            BrowseMenu(app.menu, topBarBottom, navBar) { url -> tabPage.openFromMenu(url) { browseMenu = false } }
                        }
                    }
                }
            }
        }
        TopBar(app, page, home = { app.page(SiteTab.HOME).goToRoot(); selection = SiteTab.HOME },
            account = { showingAccount = true },
            modifier = Modifier.align(Alignment.TopCenter).onGloballyPositioned {
                val bottom = with(density) { it.size.height.toDp() }
                topBarBottom = bottom
                page.setTopInset(bottom.value)
            })
        // The bars make way for the keyboard.
        AnimatedVisibility(WindowInsets.ime.getBottom(density) == 0, Modifier.align(Alignment.BottomStart), enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
            FloatingBars(page, selection, ::select, navBar, Modifier)
        }
    }

    when (page.panel) {
        ControlPanel.SORT -> SortSheet(page)
        ControlPanel.FILTERS -> FiltersSheet(page, app.genreSets, app.savedFilters)
        ControlPanel.FORMAT -> FormatSheet(page)
        null -> {}
    }
    if (showingAccount) AccountSheet(app, navBar) { showingAccount = false }
}

/** One tab's web view, with its error message when a page doesn't load. */
@Composable
private fun PageView(page: SitePage, visible: Boolean) {
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { page.view }, modifier = Modifier.fillMaxSize(),
            update = { it.visibility = if (visible) View.VISIBLE else View.INVISIBLE })
        val problem = page.problem
        if (visible && problem != null) {
            Surface(Modifier.align(Alignment.Center).padding(24.dp), shape = RoundedCornerShape(16.dp), tonalElevation = 6.dp, shadowElevation = 6.dp) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Couldn't load Deku Deals", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text(problem, fontSize = 13.sp)
                    Button(onClick = { page.reload() }) { Text("Try again") }
                }
            }
        }
    }
}

/** Logo (tap for the home page), the account button, a list's row of controls, and the loading line. */
@Composable
private fun TopBar(app: AppState, page: SitePage, home: () -> Unit, account: () -> Unit, modifier: Modifier) {
    val compact = page.compact
    val logo by animateDpAsState(if (compact) 20.dp else 28.dp, tween(400), label = "logo")
    val icon by animateDpAsState(if (compact) 22.dp else 28.dp, tween(400), label = "icon")
    val rowHeight by animateDpAsState(if (compact) 36.dp else 52.dp, tween(400), label = "row")
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)).statusBarsPadding().animateContentSize(tween(250))) {
        Box(Modifier.fillMaxWidth().height(rowHeight).padding(horizontal = 12.dp)) {
            Image(painterResource(R.drawable.deku_logo), contentDescription = "Deku Deals home",
                modifier = Modifier.align(Alignment.Center).height(logo).clickable(onClick = home))
            Box(Modifier.align(Alignment.CenterEnd).size(44.dp).clickable(onClick = account), contentAlignment = Alignment.Center) {
                ProfileIcon(app, if (compact) 22.dp else 30.dp)
            }
        }
        // The Search tab's search page and results have the app's search field (not on pages opened from them).
        if (page.showsSearchBar && page.searchQuery != null && !compact) SearchField(page)
        page.controls?.let { ControlsRow(page, it) }
        if (page.loading) {
            LinearProgressIndicator(progress = { page.progress }, modifier = Modifier.fillMaxWidth().height(2.dp), color = Theme.blue,
                trackColor = Color.Transparent, drawStopIndicator = {})
        } else {
            HorizontalDivider(thickness = 0.5.dp)
        }
    }
}

/**
 * The Search tab's search field, under the logo: it shows what the page on screen searched for, and Search on the
 * keyboard loads the results. While typing, Cancel beside it puts the keyboard away.
 */
@Composable
private fun SearchField(page: SitePage) {
    var query by remember { mutableStateOf(page.searchQuery ?: "") }
    var searching by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(page.url) { page.searchQuery?.let { query = it } }
    // The cursor goes in if the tab was opened for it; a field just put on screen needs a moment first.
    LaunchedEffect(page.wantsCursor) {
        if (!page.wantsCursor) return@LaunchedEffect
        kotlinx.coroutines.delay(150)
        try { focus.requestFocus() } catch (e: Exception) {}
        page.wantsCursor = false
    }
    LaunchedEffect(query) { page.searchDraft = query }
    LaunchedEffect(page.searchPrefill) { if (page.searchPrefill > 0) { query = page.searchDraft; try { focus.requestFocus() } catch (e: Exception) {} } }
    // A search chosen from the recent ones puts the keyboard away.
    LaunchedEffect(page.url) { if (searching) focusManager.clearFocus() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { page.searchFocused = false } }
    fun search() {
        val text = query.trim()
        focusManager.clearFocus()
        if (text.isNotEmpty()) page.search(text)
    }
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).height(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Search, null, tint = muted, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f).padding(start = 6.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text("Search games, DLC and more", color = muted, fontSize = 17.sp, maxLines = 1)
                BasicTextField(query, { query = it }, singleLine = true,
                    textStyle = TextStyle(fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(Theme.blue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { searching = it.isFocused; page.searchFocused = it.isFocused })
            }
            if (searching && query.isNotEmpty()) {
                Icon(Icons.Filled.Cancel, contentDescription = "Clear", tint = muted, modifier = Modifier.size(20.dp).clickable { query = "" })
            }
        }
        AnimatedVisibility(searching) {
            Text("Cancel", color = Theme.blue, fontSize = 17.sp, modifier = Modifier.padding(start = 10.dp).clickable {
                focusManager.clearFocus()
                query = page.searchQuery ?: ""
            })
        }
    }
}

/**
 * The recent searches, over the page while the search field has the cursor: tap one to search again, the arrow puts it
 * in the field to change, the cross removes it. They narrow as you type.
 */
@Composable
private fun SearchHistoryList(page: SitePage, history: SearchHistory, topInset: Dp) {
    val terms = history.matching(page.searchDraft)
    if (!page.searchFocused || terms.isEmpty()) return
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = topInset)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", color = muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton({ history.clear() }) { Text("Clear", color = Theme.blue) }
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(terms, key = { it }) { term ->
                Row(Modifier.fillMaxWidth().clickable { page.search(term) }.padding(start = 16.dp, end = 4.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.History, null, tint = muted, modifier = Modifier.size(20.dp))
                    Text(term, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                    Box(Modifier.size(44.dp).clickable { page.searchDraft = term; page.searchPrefill += 1 }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.NorthWest, "Use $term in the search field", tint = muted, modifier = Modifier.size(20.dp))
                    }
                    Box(Modifier.size(44.dp).clickable { history.remove(term) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, "Remove $term", tint = muted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}


/** A list's Sort, Filters and layout buttons, under the logo in the same bar. Each opens its sheet. */
@Composable
private fun ControlsRow(page: SitePage, controls: ListControls) {
    val format = FormatUrl.format(page.url)
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (controls.sorts.isNotEmpty()) {
            Pill("Sort: ${controls.sortTitle}", chevron = true, modifier = Modifier.weight(1f)) { page.panel = ControlPanel.SORT }
        }
        if (page.chips.isNotEmpty() || controls.facets.isNotEmpty() || format != null) {
            val count = page.chips.size + if (format?.inUse == true) 1 else 0
            Pill(if (count == 0) "Filters" else "Filters · $count", on = count > 0) { page.panel = ControlPanel.FILTERS }
        }
        controls.layout?.let { layout ->
            val list = layout.title.lowercase().startsWith("list")
            Box(Modifier.size(width = 40.dp, height = 32.dp).clip(CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f), CircleShape)
                .clickable { page.replace(FormatUrl.link(layout.href)) }, contentAlignment = Alignment.Center) {
                Icon(if (list) Icons.AutoMirrored.Filled.List else Icons.Filled.GridView, contentDescription = layout.title, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun Pill(title: String, chevron: Boolean = false, on: Boolean = false, modifier: Modifier = Modifier, action: () -> Unit) {
    val shape = CircleShape
    Row(modifier.height(32.dp).clip(shape)
        .background(if (on) Theme.blue else Color.Transparent)
        .border(1.dp, if (on) Theme.blue else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f), shape)
        .clickable(onClick = action).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = if (chevron) Modifier.weight(1f, fill = false) else Modifier)
        if (chevron) Icon(Icons.Filled.KeyboardArrowDown, null, modifier = Modifier.size(16.dp))
    }
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerp(a: Dp, b: Dp, t: Float) = a + (b - a) * t
private fun ramp(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The tab bar and, on a list with several pages, the page selector above it, floating over the page. As the page
 * scrolls down they shrink together: the tab bar to a small circle with the current tab's icon, the selector to a pill
 * beside it. Scrolling up grows them back. One number (`barProgress`, 0 to 1) drives both.
 */
@Composable
private fun FloatingBars(page: SitePage, selection: SiteTab, select: (SiteTab) -> Unit, navBar: Dp, modifier: Modifier) {
    val p by animateFloatAsState(page.barProgress, if (page.barSettling) tween(600, easing = FastOutSlowInEasing) else snap(), label = "bars")
    BoxWithConstraints(modifier.fillMaxWidth().height(150.dp + navBar).padding(start = 16.dp, bottom = 4.dp + navBar)) {
        val full = maxWidth - 16.dp
        page.paging?.let { (current, last) ->
            Box(Modifier.align(Alignment.BottomStart).offset(x = lerp(0.dp, 60.dp, p), y = lerp(-(64 + 8).dp, 0.dp, p))
                .size(width = lerp(full, full - 60.dp, p), height = 52.dp).glass()) {
                PageSelector(page, current, last)
            }
        }
        Box(Modifier.align(Alignment.BottomStart).size(width = lerp(full, 52.dp, p), height = lerp(64.dp, 52.dp, p)).glass(),
            contentAlignment = Alignment.Center) {
            // Hidden controls are left out, so they don't catch touches meant for the page or the other control.
            if (p < 0.35f) Row(Modifier.requiredWidth(full).padding(horizontal = 6.dp).alpha(1 - ramp(p, 0f, 0.35f))) {
                SiteTab.entries.forEach { tab ->
                    val on = tab == selection
                    Column(Modifier.weight(1f).heightIn(min = 52.dp).clip(CircleShape)
                        .background(if (on) Theme.blue.copy(alpha = 0.15f) else Color.Transparent)
                        .then(if (p < 0.3f) Modifier.clickable { select(tab) } else Modifier),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        val color = if (on) Theme.blue else MaterialTheme.colorScheme.onSurface
                        Icon(tab.icon, contentDescription = tab.title, tint = color, modifier = Modifier.size(29.dp))
                    }
                }
            }
            if (p > 0.65f) Box(Modifier.size(52.dp).alpha(ramp(p, 0.65f, 1f)).then(if (p > 0.7f) Modifier.clickable { page.showBars() } else Modifier),
                contentAlignment = Alignment.Center) {
                Icon(selection.icon, contentDescription = "Show tab bar", tint = Theme.blue, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun PageSelector(page: SitePage, current: Int, last: Int) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp, 40.dp).alpha(if (current <= 1) 0.3f else 1f).clickable(enabled = current > 1) { page.goToPage(current - 1) },
            contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
        }
        Spacer(Modifier.weight(1f))
        Box {
            Row(Modifier.clip(CircleShape).clickable { open = true }.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (page.countingPages) "Finding the last page…" else "Page $current of $last${if (page.morePages) "+" else ""}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.UnfoldMore, null, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                // First, so it is beside the finger and not past a long list of pages.
                if (page.morePages && !page.countingPages) {
                    DropdownMenuItem(text = { Text("Find the last page") }, onClick = { open = false; page.countPages() })
                    HorizontalDivider(thickness = 0.5.dp)
                }
                for (number in 1..maxOf(last, 1)) {
                    DropdownMenuItem(text = { Text("Page $number", fontWeight = if (number == current) FontWeight.Bold else FontWeight.Normal) },
                        onClick = { open = false; page.goToPage(number) })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(44.dp, 40.dp).alpha(if (current >= last) 0.3f else 1f).clickable(enabled = current < last) { page.goToPage(current + 1) },
            contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
        }
    }
}

/** A capsule in the bars' frosted color, with a soft shadow. */
@Composable
private fun Modifier.glass(): Modifier {
    val shape = CircleShape
    return this.shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.25f))
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
        .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f), shape)
}

/** The Browse tab: the site's Browse links in a set order, then the signed-in user's own lists from the site's menu. */
@Composable
private fun BrowseMenu(menu: SiteMenu?, topInset: Dp, navBar: Dp, open: (String) -> Unit) {
    val digital = "filter%5Bformat%5D=digital&filter%5Bdiscount%5D=discounted&sort=hottest"
    val groups: List<Pair<String, List<Pair<String, String>>>> = listOf(
        "Browse" to listOf("Games" to "/games", "Hottest Deals" to "/hottest", "Recent Price Drops" to "/recent-drops",
            "Bang for your Buck" to "/bang-for-your-buck", "Ending Soon" to "/ending-soon", "Most Wanted" to "/most-wanted",
            "eShop Sales" to "/eshop-sales",
            "PlayStation Store Deals" to "/games?filter%5Bstore%5D=playstation_us&$digital",
            "Xbox Store Deals" to "/games?filter%5Bstore%5D=microsoft_us&$digital"),
        "More games" to listOf("Upcoming Releases" to "/upcoming-releases", "Recently Released" to "/recently-released",
            "Top Rated Games" to "/top-rated", "Highly Rated" to "/highest-rated", "Staff Picks" to "/staff-picks",
            "Deepest Discounts" to "/deepest-discounts", "Newly Listed" to "/newest-listings", "Trending Games" to "/trending",
            "Switch 2 Upgrades" to "/switch-2-upgrades", "Game-Key Cards" to "/guides/about-game-key-card-games",
            "Accessory Guides" to "/switch-2#guides"),
        "Other" to listOf("Hardware" to "/hardware", "Gift Cards" to "/giftcards", "amiibo" to "/amiibo", "DLC" to "/dlc"),
    )
    // The user's own lists (Wishlist, Collection, custom lists) come from the site's menu.
    val own = menu?.sections.orEmpty().filter { !it.title.contains("browse", ignoreCase = true) }
        .map { section -> section.title to section.items }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentPadding = PaddingValues(top = topInset + 8.dp, bottom = 90.dp + navBar, start = 16.dp, end = 16.dp)) {
        (groups + own).forEach { (title, items) ->
            item(key = "head-$title") { GroupHeader(title) }
            item(key = "group-$title") {
                Group {
                    items.forEachIndexed { index, (name, link) ->
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.5.dp)
                        Row(Modifier.fillMaxWidth().clickable { open(if (link.startsWith("http")) link else Config.url(link)) }
                            .padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, fontSize = 17.sp, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GroupHeader(title: String) {
    Text(title.uppercase(), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp))
}

/** An inset, rounded group of rows. */
@Composable
internal fun Group(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

/** The account pages over the current tab, with the GameFly and subscription settings, closed with Done or Back. */
@Composable
private fun AccountSheet(app: AppState, navBar: Dp, close: () -> Unit) {
    val page = app.accountPage
    LaunchedEffect(Unit) { page.setBottomSafe(navBar.value); page.start() }
    var gameFly by remember { mutableStateOf(app.plan.enabled) }
    var budget by remember { mutableStateOf(app.plan.budget) }
    var psPlus by remember { mutableStateOf(app.subscriptions.psPlus) }
    var gamePass by remember { mutableStateOf(app.subscriptions.gamePass) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { if (page.canGoBack) page.goBack() else close() }
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding()) {
                Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp)) {
                    Text("Account", fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.align(Alignment.Center))
                    TextButton(onClick = close, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text("Done", color = Theme.blue, fontWeight = FontWeight.SemiBold)
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    ProfilePictureRow(app)
                    Spacer(Modifier.height(10.dp))
                    Setting("GameFly", "Show rent and buy options on game pages", gameFly) { gameFly = it; app.plan.enabled = it }
                    if (gameFly) {
                        Spacer(Modifier.height(8.dp))
                        Setting("Budget Playable only", "Only show games the Budget plan can rent", budget) { budget = it; app.plan.budget = it }
                    }
                    Spacer(Modifier.height(8.dp))
                    Setting("PlayStation Plus", "Label games included with it", psPlus) {
                        psPlus = it; app.subscriptions.psPlus = it; app.subscriptionsChanged()
                    }
                    Spacer(Modifier.height(8.dp))
                    Setting("Game Pass", "Label games with the lowest plan that has them", gamePass) {
                        gamePass = it; app.subscriptions.gamePass = it; app.subscriptionsChanged()
                    }
                }
                HorizontalDivider(thickness = 0.5.dp)
                AndroidView(factory = { page.view }, modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun Setting(title: String, detail: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp)
            Text(detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        Switch(on, change, colors = SwitchDefaults.colors(checkedTrackColor = Theme.blue, checkedThumbColor = Color.White))
    }
}


/** The profile picture in a circle, or the generic account symbol when there is none. */
@Composable
private fun ProfileIcon(app: AppState, size: Dp) {
    val image = app.profilePicture.image
    if (image != null) {
        Image(image, contentDescription = "Account", contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape).border(1.5.dp, Theme.blue, CircleShape))
    } else {
        Icon(Icons.Filled.AccountCircle, contentDescription = "Account", tint = Theme.blue, modifier = Modifier.size(size))
    }
}

/** The account sheet's row for choosing (or removing) the profile picture with the photo picker. */
@Composable
private fun ProfilePictureRow(app: AppState) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) app.profilePicture.set(uri)
    }
    val has = app.profilePicture.image != null
    Row(verticalAlignment = Alignment.CenterVertically) {
        ProfileIcon(app, 44.dp)
        Spacer(Modifier.width(12.dp))
        Text("Profile picture", fontSize = 17.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(if (has) "Change" else "Choose", color = Theme.blue)
        }
        if (has) TextButton(onClick = { app.profilePicture.remove() }) { Text("Remove", color = Color(0xFFE5484D)) }
    }
}
