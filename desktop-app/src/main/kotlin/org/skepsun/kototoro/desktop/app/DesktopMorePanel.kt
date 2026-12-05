package org.skepsun.kototoro.desktop.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.skepsun.kototoro.core.appearance.VisualPreferenceKeys
import org.skepsun.kototoro.core.appearance.VisualPreset
import org.skepsun.kototoro.core.appearance.VisualPresets
import org.skepsun.kototoro.core.ui.settings.SettingsGroup
import org.skepsun.kototoro.core.ui.settings.SettingsRowDivider
import org.skepsun.kototoro.core.ui.settings.SettingsSectionHeader
import org.skepsun.kototoro.core.ui.settings.SettingsValueRow
import org.skepsun.kototoro.core.ui.theme.LocalInterfaceStyleTokens
import org.skepsun.kototoro.settings.compose.SettingsIconTone
import org.skepsun.kototoro.settings.compose.SettingsLeadingIcon
import org.skepsun.kototoro.settings.compose.SettingsMaterialIcons

/**
 * Android's "更多" tab, as a master-detail page on the desktop: the sections sit on the left and their entries on the
 * right; opening an entry keeps the section's entries on the left as the level-2 master list, and its page is shown in
 * place instead of taking the whole window. A page that owns a list (the extension manager's sources) pushes another
 * level, so the left bar mirrors whatever depth the page offers and "‹ back" pops one level at a time.
 */
@Composable
internal fun DesktopMorePanel(controller: DesktopController, enabled: Boolean, onExitRequest: () -> Unit = {}) {
    val state by controller.state.collectAsState()
    var dialog by remember { mutableStateOf<DesktopMoreDialog?>(null) }
    var section by rememberSaveable { mutableStateOf(DesktopMoreSection.CONTENT) }
    var opened by rememberSaveable { mutableStateOf<DesktopMoreEntry?>(null) }
    // The levels a page opened inside the entry. The column draws the last one; "‹ back" pops it, so any page that
    // offers a list can keep drilling down without the stack being capped at a fixed depth.
    var trail by rememberSaveable(stateSaver = moreTrailSaver) {
        mutableStateOf<List<MoreSubTarget>>(emptyList())
    }

    fun closeEntry() {
        opened = null
        trail = emptyList()
    }

    fun openEntry(entry: DesktopMoreEntry) {
        opened = entry
        trail = emptyList()
    }

    fun pushSub(target: MoreSubTarget) {
        trail = trail + target
    }

    fun popSub() {
        trail = trail.dropLast(1)
    }

    fun selectSub(key: String) {
        val current = trail.lastOrNull() ?: return
        trail = trail.dropLast(1) + current.withKey(key)
    }

    val topInset = Modifier.padding(top = LocalDesktopTopInset.current)
    // Read here, in composition: the AnimatedContent transitionSpec is not composable in this Compose version.
    val siblingShiftPx = with(LocalDensity.current) { MoreSiblingShift.roundToPx() }
    val leftState = when {
        opened == null -> MoreLeftState.Sections
        trail.isEmpty() -> MoreLeftState.Entries(opened!!)
        else -> {
            val entry = opened!!
            val level = trail.size
            // The first deeper level goes back to the section's entry list; a deeper one goes back to the level below.
            val backLabel = if (level == 1) desktopMoreSectionLabel(entry.section) else trail[level - 2].title
            MoreLeftState.Deeper(entry, trail.last(), level, backLabel)
        }
    }

    if (LocalDesktopWindowWidth.current >= 1000.dp) {
        Row(Modifier.fillMaxSize().then(topInset).testTag("settings-two-pane")) {
            Box(Modifier.width(MorePaneWidth).fillMaxHeight()) {
                AnimatedContent(
                    targetState = leftState,
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    // A selection change inside one level keeps its key, so only a level change earns the slide.
                    contentKey = { it.key },
                    transitionSpec = {
                        val initialDepth = initialState.depth
                        val targetDepth = targetState.depth
                        when {
                            targetDepth > initialDepth ->
                                (fadeIn(tween(MoreLevelDuration)) + slideInHorizontally(tween(MoreLevelDuration)) { -it }) togetherWith
                                    (fadeOut(tween(MoreLevelDuration)) + slideOutHorizontally(tween(MoreLevelDuration)) { -it })
                            targetDepth < initialDepth ->
                                (fadeIn(tween(MoreLevelDuration)) + slideInHorizontally(tween(MoreLevelDuration)) { -it }) togetherWith
                                    (fadeOut(tween(MoreLevelDuration)) + slideOutHorizontally(tween(MoreLevelDuration)) { it })
                            else -> fadeIn(tween(MoreLevelDuration)) togetherWith fadeOut(tween(MoreLevelDuration))
                        }
                    },
                    label = "more-master",
                ) { level ->
                    when (level) {
                        MoreLeftState.Sections -> DesktopMoreSectionList(section, enabled) { section = it }
                        is MoreLeftState.Entries -> DesktopMoreEntryList(level.entry.section, level.entry, enabled,
                            onBack = ::closeEntry, onOpen = ::openEntry)
                        is MoreLeftState.Deeper -> DesktopMoreSubLevelList(level.backLabel, level.target, state, enabled,
                            onBack = ::popSub, onSelect = ::selectSub)
                    }
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
            // The page already ends at the rail inset (`pageInsets`), so the detail pane must not inset again.
            Box(Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(
                    targetState = opened,
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    transitionSpec = {
                        val initial = initialState
                        val target = targetState
                        if (initial == null && target != null) {
                            // The section's entries and the entry page meet from the left.
                            (fadeIn(tween(MoreLevelDuration)) + slideInHorizontally(tween(MoreLevelDuration)) { -it / 3 }) togetherWith
                                (fadeOut(tween(MoreLevelDuration)) + slideOutHorizontally(tween(MoreLevelDuration)) { it / 3 })
                        } else if (initial != null && target == null) {
                            (fadeIn(tween(MoreLevelDuration)) + slideInHorizontally(tween(MoreLevelDuration)) { it / 3 }) togetherWith
                                (fadeOut(tween(MoreLevelDuration)) + slideOutHorizontally(tween(MoreLevelDuration)) { -it / 3 })
                        } else if (initial != null && target != null) {
                            // Sibling entries: a short directional fade, up for the entry above and down for the one below.
                            if (target.ordinal < initial.ordinal) {
                                (fadeIn(tween(MoreSiblingDuration)) + slideInVertically(tween(MoreSiblingDuration)) { siblingShiftPx }) togetherWith
                                    (fadeOut(tween(MoreSiblingDuration)) + slideOutVertically(tween(MoreSiblingDuration)) { -siblingShiftPx })
                            } else {
                                (fadeIn(tween(MoreSiblingDuration)) + slideInVertically(tween(MoreSiblingDuration)) { -siblingShiftPx }) togetherWith
                                    (fadeOut(tween(MoreSiblingDuration)) + slideOutVertically(tween(MoreSiblingDuration)) { siblingShiftPx })
                            }
                        } else {
                            fadeIn(tween(MoreLevelDuration)) togetherWith fadeOut(tween(MoreLevelDuration))
                        }
                    },
                    label = "more-detail",
                ) { entry ->
                    if (entry == null) {
                        DesktopMoreSectionBody(section, enabled, ::openEntry)
                    } else {
                        AnimatedContent(
                            targetState = trail.lastOrNull(),
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                if (initialState == null && targetState != null) {
                                    (fadeIn(tween(MoreLevelDuration)) + slideInHorizontally(tween(MoreLevelDuration)) { -it / 3 }) togetherWith
                                        (fadeOut(tween(MoreLevelDuration)) + slideOutHorizontally(tween(MoreLevelDuration)) { it / 3 })
                                } else if (initialState != null && targetState == null) {
                                    (fadeIn(tween(MoreLevelDuration)) + slideInHorizontally(tween(MoreLevelDuration)) { it / 3 }) togetherWith
                                        (fadeOut(tween(MoreLevelDuration)) + slideOutHorizontally(tween(MoreLevelDuration)) { -it / 3 })
                                } else {
                                    fadeIn(tween(MoreSiblingDuration)) togetherWith fadeOut(tween(MoreSiblingDuration))
                                }
                            },
                            label = "more-sub-detail",
                        ) { target ->
                            if (target == null) {
                                DesktopMoreInlinePane(entry, controller, state, enabled, onExitRequest, ::pushSub) { dialog = it }
                            } else {
                                DesktopMoreSubPane(target, controller, state)
                            }
                        }
                    }
                }
            }
        }
    } else if (opened == null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(topInset)
            .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DesktopMoreSection.entries.forEach { candidate ->
                DesktopMoreSectionBodyContent(candidate, enabled, ::openEntry)
            }
        }
    } else {
        val entry = opened!!
        Column(Modifier.fillMaxSize().then(topInset)) {
            DesktopMoreLevelHeader(entry, onBack = ::closeEntry, backTag = "more-back",
                trailing = if (entry == DesktopMoreEntry.CRASH_LOGS) {
                    { TextButton(onClick = { controller.clearCrashLogs() }, enabled = enabled, modifier = Modifier.testTag("crash-logs-clear")) {
                        Text(AndroidStrings["clear"])
                    } }
                } else null)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                DesktopMoreInlineContent(entry, controller, state, enabled, onExitRequest,
                    onOpenSource = { controller.sourceSettings(it) }) { dialog = it }
            }
        }
    }
    DesktopMoreDialogs(controller, state, enabled, dialog) { dialog = it }
}

private val MoreLevelDuration = 180
private val MoreSiblingDuration = 170
private val MoreSiblingShift = 14.dp

/** The width of the left list column; a name for the number the master-detail split has always used. */
private val MorePaneWidth = 280.dp

/**
 * One row of any left-column level. Sections, entries and page-owned lists all use this row, so the levels share the
 * corner radius, the 16/12 dp inner padding, the title/summary typography and the selection rule; only the leading
 * icon differs. The icon slot stays laid out when a row has no icon, which keeps the text column of every level on one
 * line instead of letting the section labels drift left of the entry titles.
 */
@Composable
private fun DesktopMoreRow(
    title: String,
    summary: String?,
    icon: String?,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val tokens = LocalInterfaceStyleTokens.current
    val isIosStyle = LocalDesktopInterfaceStyle.current == DesktopInterfaceStyle.IOS
    val background by animateColorAsState(
        if (selected) {
            // Same two-branch rule as the navigation rail: the accent indicator on iOS, the Material container
            // colour otherwise.
            if (isIosStyle) MaterialTheme.colorScheme.onSurface.copy(alpha = .10f)
            else MaterialTheme.colorScheme.secondaryContainer
        } else Color.Transparent,
        tween(MoreLevelDuration),
        label = "more-row-selection",
    )
    Row(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(tokens.sectionCornerRadius))
        .background(background)
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            SettingsLeadingIcon(
                imageVector = SettingsMaterialIcons.Settings,
                icon = rememberDesktopPainter(icon),
                tone = SettingsIconTone.SECONDARY,
            )
        } else {
            Spacer(Modifier.size(tokens.settingsItemIconContainerSize))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                color = selectedContentColor(selected, isIosStyle))
            summary?.let { text ->
                Text(text, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** "‹ <parent>", the one row every level above the first starts with. */
@Composable
private fun DesktopMoreBackRow(label: String, enabled: Boolean, onBack: () -> Unit) {
    val tokens = LocalInterfaceStyleTokens.current
    Row(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(tokens.sectionCornerRadius))
        .clickable(enabled = enabled, onClick = onBack)
        .padding(vertical = 12.dp)
        .testTag("more-back"),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource("icons/ic_arrow_forward.svg"), desktopText("common.back"), tint = Ink,
            modifier = Modifier.size(18.dp).graphicsLayer(scaleX = -1f))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The level-1 half of the page: the three sections, each one a row with the selection container behind it. */
@Composable
private fun DesktopMoreSectionList(selected: DesktopMoreSection, enabled: Boolean, onSelect: (DesktopMoreSection) -> Unit) {
    // The right pane opens on a 14 sp/20 dp line inset 8 dp (SettingsSectionHeader at 8 + its leading), so its first
    // baseline sits at 22.8 dp. This list's 16 sp/24 dp line starts after the row's 12 dp padding, giving a baseline at
    // top + 12 + 17.5 dp: matching 22.8 dp needs a negative inset, so text baselines cannot be aligned with padding.
    // 16 dp is used here instead so the selection container keeps clear of the window edge; every deeper level uses
    // the same value so all left levels start on one line.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 24.dp, end = 24.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DesktopMoreSection.entries.forEach { candidate ->
            DesktopMoreRow(
                title = desktopMoreSectionLabel(candidate),
                summary = null,
                icon = null,
                selected = candidate == selected,
                enabled = enabled,
                testTag = "settings-section:${candidate.name}",
            ) { onSelect(candidate) }
        }
    }
}

/** The level-2 half of the left bar: "‹ Sections" then the open section's entries, the current one highlighted. */
@Composable
private fun DesktopMoreEntryList(
    section: DesktopMoreSection,
    selected: DesktopMoreEntry,
    enabled: Boolean,
    onBack: () -> Unit,
    onOpen: (DesktopMoreEntry) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 24.dp, end = 24.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DesktopMoreBackRow(desktopText("more.sections"), enabled, onBack)
        DesktopMoreEntry.entries.filter { it.section == section }.forEach { candidate ->
            DesktopMoreRow(
                title = candidate.title,
                summary = candidate.summary,
                icon = candidate.icon,
                selected = candidate == selected,
                enabled = enabled,
                testTag = "more-entry:${candidate.name}",
            ) { onOpen(candidate) }
        }
    }
}

/**
 * The level-3+ half: the list an entry page owns, mirrored beside its page. The selected row is the one whose detail
 * the right pane shows; "‹ back" pops one level from the stack, whatever the depth.
 */
@Composable
private fun DesktopMoreSubLevelList(
    backLabel: String,
    target: MoreSubTarget,
    state: DesktopAppState,
    enabled: Boolean,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val rows = moreSubRows(target, state)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 24.dp, end = 24.dp, top = 16.dp)
        .testTag("more-sub-list:${target.kind.name}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DesktopMoreBackRow(backLabel, enabled, onBack)
        rows.forEach { row ->
            DesktopMoreRow(
                title = row.title,
                summary = row.summary,
                icon = row.icon,
                selected = row.key == target.key,
                enabled = enabled,
                testTag = row.testTag,
            ) { onSelect(row.key) }
        }
    }
}

/** The rows a deeper level offers, read from the live state so a page changes them without a second copy. */
private fun moreSubRows(target: MoreSubTarget, state: DesktopAppState): List<MoreLevelRow> = when (target) {
    is MoreSubTarget.Source -> state.sources.map { listing ->
        MoreLevelRow(
            key = listing.source.name,
            title = listing.displayName,
            summary = listOf(
                DesktopSourceLabels.contentType(listing.source.contentType),
                DesktopSourceLabels.ecosystem(listing.ecosystem),
                listing.source.locale,
            ).joinToString(" · "),
            testTag = "more-sub:source:${listing.source.name}",
        )
    }
}

/** The rail's content colours: the accent on iOS, the container's content on Material. */
@Composable
private fun selectedContentColor(isSelected: Boolean, isIosStyle: Boolean): Color = when {
    !isSelected -> MaterialTheme.colorScheme.onSurface
    isIosStyle -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSecondaryContainer
}

/** The level-1 right pane: the selected section's entries, one card each, as the old full page drew them. */
@Composable
private fun DesktopMoreSectionBody(
    section: DesktopMoreSection,
    enabled: Boolean,
    onOpen: (DesktopMoreEntry) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DesktopMoreSectionBodyContent(section, enabled, onOpen)
    }
}

@Composable
private fun DesktopMoreSectionBodyContent(
    section: DesktopMoreSection,
    enabled: Boolean,
    onOpen: (DesktopMoreEntry) -> Unit,
) {
    SettingsSectionHeader(desktopMoreSectionLabel(section))
    val entries = DesktopMoreEntry.entries.filter { it.section == section }
    if (section == DesktopMoreSection.ABOUT) {
        // Android's about page keeps the support links in their own group; the browser tooling sits below them.
        DesktopMoreEntryGroup(entries.filter { it != DesktopMoreEntry.BROWSER }, enabled, onOpen)
        SettingsSectionHeader(desktopText("more.advancedTools"))
        DesktopMoreEntryGroup(entries.filter { it == DesktopMoreEntry.BROWSER }, enabled, onOpen)
    } else {
        DesktopMoreEntryGroup(entries, enabled, onOpen)
    }
}

@Composable
private fun DesktopMoreEntryGroup(entries: List<DesktopMoreEntry>, enabled: Boolean, onOpen: (DesktopMoreEntry) -> Unit) {
    SettingsGroup {
        entries.forEachIndexed { index, entry ->
            if (index > 0) SettingsRowDivider()
            SettingsValueRow(entry.title, entry.summary, null, enabled, { onOpen(entry) },
                testTag = entry.testTag, leadingIcon = entry.icon?.let { rememberDesktopPainter(it) })
        }
    }
}

/** The level-2 right pane: breadcrumb, then the entry's content without a header or back arrow of its own. */
@Composable
private fun DesktopMoreInlinePane(
    entry: DesktopMoreEntry,
    controller: DesktopController,
    state: DesktopAppState,
    enabled: Boolean,
    onExitRequest: () -> Unit,
    onOpenSub: (MoreSubTarget) -> Unit,
    onDialog: (DesktopMoreDialog) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        DesktopMoreBreadcrumb(entry, trailing = if (entry == DesktopMoreEntry.CRASH_LOGS) {
            // The crash-log page keeps no bar in place; its only action (and the list's summary) lives here.
            { TextButton(onClick = { controller.clearCrashLogs() }, enabled = enabled, modifier = Modifier.testTag("crash-logs-clear")) {
                Text(AndroidStrings["clear"])
            } }
        } else null)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            DesktopMoreInlineContent(entry, controller, state, enabled, onExitRequest,
                onOpenSource = { onOpenSub(MoreSubTarget.Source(it, entry.title)) }, onDialog = onDialog)
        }
    }
}

/**
 * The right pane of a deeper level. The page itself is the selected row's detail; a page that has no list of its own
 * never reaches here, so the stack only grows where the user can actually pick a different item.
 */
@Composable
private fun DesktopMoreSubPane(
    target: MoreSubTarget,
    controller: DesktopController,
    state: DesktopAppState,
) {
    when (target) {
        is MoreSubTarget.Source -> {
            LaunchedEffect(target.key) { controller.loadSourcePreferences(target.key) }
            // A stale tree from another source would draw the wrong page for a frame; wait for this source's own tree.
            if (state.preferences?.source?.name == target.key) {
                Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    DesktopSourcePreferences(controller, state)
                }
            }
        }
    }
}

@Composable
private fun DesktopMoreLevelHeader(
    entry: DesktopMoreEntry,
    onBack: () -> Unit,
    backTag: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onBack)
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .testTag(backTag),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource("icons/ic_arrow_forward.svg"), desktopText("common.back"), tint = Ink,
                modifier = Modifier.size(18.dp).graphicsLayer(scaleX = -1f))
            Spacer(Modifier.width(4.dp))
            Text(desktopText("more.sections"), style = MaterialTheme.typography.bodyMedium, color = Ink)
        }
        DesktopMoreBreadcrumb(entry, trailing)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun DesktopMoreBreadcrumb(entry: DesktopMoreEntry, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(desktopMoreSectionLabel(entry.section), style = MaterialTheme.typography.bodyMedium, color = Muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("›", style = MaterialTheme.typography.bodyMedium, color = Muted)
        Text(entry.title, style = MaterialTheme.typography.titleSmall, color = Ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

/**
 * The entry's own page. Settings screens are drawn in place; each keeps its own scrolling and drops the shell header,
 * so the breadcrumb above is the only chrome. The actions never reach here.
 */
@Composable
private fun DesktopMoreInlineContent(
    entry: DesktopMoreEntry,
    controller: DesktopController,
    state: DesktopAppState,
    enabled: Boolean,
    onExitRequest: () -> Unit,
    onOpenSource: (String) -> Unit,
    onDialog: (DesktopMoreDialog) -> Unit,
) {
    when (entry) {
        DesktopMoreEntry.READER_SETTINGS -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopReaderSettingsPage(controller, state)
        }
        DesktopMoreEntry.PLAYBACK -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopPlaybackSettingsPage(controller, state)
        }
        DesktopMoreEntry.SOURCES -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopSourceSettingsPage(controller, state)
        }
        DesktopMoreEntry.STORAGE -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopStorageSettingsPage(controller, state)
        }
        DesktopMoreEntry.SERVICES -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopServicesPage(controller, state)
        }
        DesktopMoreEntry.DOWNLOAD_SETTINGS -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopDownloadSettingsPage(controller, state)
        }
        DesktopMoreEntry.NAV_CONFIG -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopNavigationConfigPage(controller, state)
        }
        DesktopMoreEntry.APPEARANCE -> DesktopMoreAppearance(controller, state, enabled, onDialog)
        DesktopMoreEntry.APP_UPDATES -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)) {
            DesktopAppUpdateSection(controller, state, enabled, onExitRequest, showTitle = false)
        }
        DesktopMoreEntry.CRASH_LOGS -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopCrashLogsPage(controller, state, inline = true)
        }
        DesktopMoreEntry.BROWSER -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            BrowserPanel(controller.session, inline = true)
        }
        // The three content pages keep their own scrolling and toolbars; the breadcrumb above is their only chrome.
        DesktopMoreEntry.EXTENSIONS -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopExtensionsPanel(controller, closing = !enabled, inline = true, onOpenSource = onOpenSource)
        }
        DesktopMoreEntry.DOWNLOADS -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopDownloadsPanel(controller, closing = !enabled, inline = true)
        }
        DesktopMoreEntry.BACKUPS -> Box(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            DesktopBackupsPanel(controller, closing = !enabled, inline = true)
        }
        DesktopMoreEntry.SUPPORT -> DesktopMoreSupportLinks(controller, enabled)
    }
}

/** Android's appearance group: the visual preset, the theme/style/language pickers and the glass switch. */
@Composable
private fun DesktopMoreAppearance(
    controller: DesktopController,
    state: DesktopAppState,
    enabled: Boolean,
    onDialog: (DesktopMoreDialog) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SettingsGroup {
            // One press for a coherent look, above the fine-grained rows it writes: the dialog lists the exact theme
            // and interface style each preset sets, and the row below takes it back.
            SettingsValueRow(
                desktopText("more.visualPreset"),
                desktopText("more.visualPresetDetail"),
                VisualPresets.byId(state.visualPreset)?.let { desktopText(it.titleKey) }
                    ?: desktopText("visualPreset.none"),
                enabled,
                { onDialog(DesktopMoreDialog.VISUAL_PRESET) },
                testTag = "visual-preset",
            )
            val undo = state.visualPresetUndo
            if (undo != null) {
                SettingsRowDivider()
                SettingsValueRow(
                    desktopText("visualPreset.undo"),
                    desktopText(
                        "visualPreset.undoDetail",
                        undo[VisualPreferenceKeys.INTERFACE_STYLE]?.let { name ->
                            DesktopInterfaceStyle.entries.firstOrNull { it.name == name }?.title
                        } ?: "",
                    ),
                    null,
                    enabled,
                    { controller.undoVisualPreset() },
                    testTag = "visual-preset-undo",
                )
            }
            SettingsRowDivider()
            SettingsValueRow(desktopText("more.theme"), null, state.appearance.title, enabled,
                { onDialog(DesktopMoreDialog.THEME) }, testTag = "appearance")
            SettingsRowDivider()
            SettingsValueRow(desktopText("more.interfaceStyle"), null, state.interfaceStyle.title, enabled,
                { onDialog(DesktopMoreDialog.INTERFACE_STYLE) }, testTag = "interface-style")
            SettingsRowDivider()
            SettingsValueRow(desktopText("glass.title"), desktopText("glass.moreSummary"), null, enabled,
                { controller.showGlassSettings() }, testTag = "glass-settings-open")
            SettingsRowDivider()
            SettingsValueRow(desktopText("more.language"), desktopText("more.languageDetail"),
                state.language?.let { tag -> DesktopLanguages.bundled.firstOrNull { it.tag == tag }?.nativeName ?: tag }
                    ?: desktopText("more.languageSystem"),
                enabled, { onDialog(DesktopMoreDialog.LANGUAGE) }, testTag = "language")
        }
        DesktopTrackerSettings(controller, state, enabled)
    }
}

/** Android's support group: the same published URLs, each row opening the system browser. */
@Composable
private fun DesktopMoreSupportLinks(controller: DesktopController, enabled: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SettingsGroup {
            val links = remember { desktopAboutLinks() }
            links.forEachIndexed { index, link ->
                if (index > 0) SettingsRowDivider()
                SettingsValueRow(link.title, link.url, null, enabled && link.openable,
                    { controller.openExternalUrl(link.title, link.url) },
                    testTag = "about-link:${link.key}")
            }
        }
    }
}

@Composable
private fun DesktopMoreDialogs(
    controller: DesktopController,
    state: DesktopAppState,
    enabled: Boolean,
    dialog: DesktopMoreDialog?,
    onDialog: (DesktopMoreDialog?) -> Unit,
) {
    when (dialog) {
        DesktopMoreDialog.VISUAL_PRESET -> DesktopChoiceSettingsDialog(
            title = desktopText("more.visualPreset"),
            summary = desktopText("more.visualPresetDetail"),
            bodyTag = "visual-preset-dialog",
            optionTagPrefix = "visual-preset",
            // The label carries the preview: what the preset sets is visible before anything is written.
            options = VisualPresets.all.map { preset -> visualPresetLabel(preset) to preset.id },
            selected = state.visualPreset,
            enabled = enabled,
            onPick = { id -> controller.applyVisualPreset(id); onDialog(null) },
            onDismiss = { onDialog(null) },
        )
        DesktopMoreDialog.THEME -> DesktopChoiceSettingsDialog(
            title = desktopText("more.theme"),
            summary = null,
            bodyTag = "appearance-dialog",
            optionTagPrefix = "appearance",
            options = DesktopAppearance.entries.map { it.title to it.name },
            selected = state.appearance.name,
            enabled = enabled,
            onPick = { name -> controller.appearance(DesktopAppearance.valueOf(name)); onDialog(null) },
            onDismiss = { onDialog(null) },
        )
        DesktopMoreDialog.INTERFACE_STYLE -> DesktopChoiceSettingsDialog(
            title = desktopText("more.interfaceStyle"),
            summary = null,
            bodyTag = "interface-style-dialog",
            optionTagPrefix = "interface-style",
            options = DesktopInterfaceStyle.entries.map { it.title to it.name },
            selected = state.interfaceStyle.name,
            enabled = enabled,
            onPick = { name -> controller.interfaceStyle(DesktopInterfaceStyle.valueOf(name)); onDialog(null) },
            onDismiss = { onDialog(null) },
        )
        DesktopMoreDialog.LANGUAGE -> DesktopChoiceSettingsDialog(
            title = desktopText("more.language"),
            summary = desktopText("more.languageDetail"),
            bodyTag = "language-dialog",
            optionTagPrefix = "language",
            options = listOf(desktopText("more.languageSystem") to "system") +
                DesktopLanguages.bundled.map { it.nativeName to it.tag },
            selected = state.language ?: "system",
            enabled = enabled,
            onPick = { tag -> controller.language(tag.takeUnless { it == "system" }); onDialog(null) },
            onDismiss = { onDialog(null) },
        )
        null -> Unit
    }
}

/**
 * What the left column draws. [Sections] and [Entries] are the fixed two levels; [Deeper] is the top of the stack a
 * page pushed, so its depth grows with the stack instead of stopping at a third level. [key] names the level, not the
 * selected row: changing the selection must not replay the level transition.
 */
private sealed interface MoreLeftState {
    val depth: Int
    val key: Int

    data object Sections : MoreLeftState {
        override val depth = 0
        override val key = 0
    }

    data class Entries(val entry: DesktopMoreEntry) : MoreLeftState {
        override val depth = 1
        override val key = 1 + entry.ordinal
    }

    data class Deeper(
        val entry: DesktopMoreEntry,
        val target: MoreSubTarget,
        val level: Int,
        /** The upper level's name, printed by "‹ <name>". */
        val backLabel: String,
    ) : MoreLeftState {
        override val depth = level + 1
        override val key = 100 + level * 10 + target.kind.ordinal
    }
}

/** A row a deeper level offers; the same shape for every page that supplies a list. */
private data class MoreLevelRow(
    val key: String,
    val title: String,
    val summary: String? = null,
    val icon: String? = null,
    val testTag: String,
)

/**
 * A level below the entry list. A page pushes one by calling its `onOpenSource`-style callback; the More shell does not
 * need to know how the page drew the list, only that a row was chosen.
 */
private sealed interface MoreSubTarget {
    val key: String
    val kind: MoreSubKind

    /** The name of this level; a level pushed on top of it prints it in its "‹ back" row. */
    val title: String

    fun withKey(key: String): MoreSubTarget

    data class Source(override val key: String, override val title: String) : MoreSubTarget {
        override val kind = MoreSubKind.SOURCES
        override fun withKey(key: String) = Source(key, title)
    }
}

private enum class MoreSubKind { SOURCES }

/** A level is rebuilt from its key and title, the two fields the "‹ back" row and the page identity need. */
private val moreTrailSaver = listSaver<List<MoreSubTarget>, String>(
    save = { trail -> trail.flatMap { listOf(it.key, it.title) } },
    restore = { saved ->
        saved.chunked(2).map { MoreSubTarget.Source(key = it[0], title = it[1]) }
    },
)

/** The categories the wide settings window lists on the left; each one draws its entries on the right. */
private enum class DesktopMoreSection {
    CONTENT,
    SETTINGS,
    ABOUT,
}

private fun desktopMoreSectionLabel(section: DesktopMoreSection): String = when (section) {
    DesktopMoreSection.CONTENT -> desktopText("more.content")
    DesktopMoreSection.SETTINGS -> AndroidStrings["settings"]
    DesktopMoreSection.ABOUT -> AndroidStrings["about"]
}

/**
 * One entry of a section. Opening one keeps the section's entries on the left and draws the entry's page beside them.
 */
private enum class DesktopMoreEntry(val section: DesktopMoreSection, val icon: String?) {
    EXTENSIONS(DesktopMoreSection.CONTENT, "icons/ic_extension.svg"),
    DOWNLOADS(DesktopMoreSection.CONTENT, "icons/ic_download.svg"),
    BACKUPS(DesktopMoreSection.CONTENT, "icons/ic_backup_restore.svg"),
    READER_SETTINGS(DesktopMoreSection.SETTINGS, "icons/ic_read.svg"),
    PLAYBACK(DesktopMoreSection.SETTINGS, "icons/ic_content_video.svg"),
    SOURCES(DesktopMoreSection.SETTINGS, "icons/ic_source_builtin.svg"),
    STORAGE(DesktopMoreSection.SETTINGS, "icons/ic_storage.svg"),
    SERVICES(DesktopMoreSection.SETTINGS, "icons/ic_suggestion.svg"),
    DOWNLOAD_SETTINGS(DesktopMoreSection.SETTINGS, "icons/ic_download.svg"),
    NAV_CONFIG(DesktopMoreSection.SETTINGS, "icons/ic_settings.svg"),
    APPEARANCE(DesktopMoreSection.SETTINGS, null),
    APP_UPDATES(DesktopMoreSection.ABOUT, "icons/ic_updated.svg"),
    CRASH_LOGS(DesktopMoreSection.ABOUT, null),
    SUPPORT(DesktopMoreSection.ABOUT, null),
    BROWSER(DesktopMoreSection.ABOUT, "icons/ic_web.svg"),
    ;

    val title: String
        get() = when (this) {
            EXTENSIONS -> desktopText("more.extensions")
            DOWNLOADS -> desktopText("more.downloads")
            BACKUPS -> desktopText("more.backups")
            READER_SETTINGS -> desktopText("screens.readerSettings")
            PLAYBACK -> AndroidStrings["playback_settings"]
            SOURCES -> AndroidStrings["source_preferences"]
            STORAGE -> AndroidStrings["storage_and_network"]
            SERVICES -> AndroidStrings["services"]
            DOWNLOAD_SETTINGS -> desktopText("downloadsSettings.title")
            NAV_CONFIG -> AndroidStrings["main_screen_sections"]
            APPEARANCE -> desktopText("more.appearance")
            APP_UPDATES -> AndroidStrings["updates"]
            CRASH_LOGS -> AndroidStrings["crash_logs"]
            SUPPORT -> AndroidStrings["about_group_support"]
            BROWSER -> desktopText("more.browser")
        }

    val summary: String?
        get() = when (this) {
            EXTENSIONS -> AndroidStrings["extension_management_summary"]
            DOWNLOADS -> desktopText("more.downloadsSummary")
            BACKUPS -> desktopText("more.backupsSummary")
            READER_SETTINGS -> desktopText("reader.settingsSummary")
            PLAYBACK -> desktopText("playback.moreSummary")
            SOURCES -> AndroidStrings["source_preferences_summary"]
            STORAGE -> desktopText("storage.moreSummary")
            SERVICES -> desktopText("more.servicesSummary")
            DOWNLOAD_SETTINGS -> desktopText("downloadsSettings.moreSummary")
            NAV_CONFIG -> desktopText("navSettings.moreSummary")
            APPEARANCE -> null
            APP_UPDATES -> null
            CRASH_LOGS -> AndroidStrings["crash_logs_summary"]
            SUPPORT -> null
            BROWSER -> desktopText("more.browserSummary")
        }

    /** The tags the old full page exposed, so the existing UI probes keep finding the same rows. */
    val testTag: String
        get() = when (this) {
            EXTENSIONS -> "nav:${desktopText("more.extensions")}"
            DOWNLOADS -> "nav:${desktopText("more.downloads")}"
            BACKUPS -> "nav:${desktopText("more.backups")}"
            READER_SETTINGS -> "reader-settings-open"
            PLAYBACK -> "playback-settings-open"
            SOURCES -> "source-settings-open"
            STORAGE -> "storage-settings-open"
            SERVICES -> "services-open"
            DOWNLOAD_SETTINGS -> "download-settings-open"
            NAV_CONFIG -> "nav-config-open"
            APPEARANCE -> "appearance-open"
            APP_UPDATES -> "more-app-updates"
            CRASH_LOGS -> "app-crash-logs"
            SUPPORT -> "more-support-links"
            BROWSER -> "nav:${desktopText("more.browser")}"
        }
}

private enum class DesktopMoreDialog {
    VISUAL_PRESET,
    THEME,
    INTERFACE_STYLE,
    LANGUAGE,
}

/** "iOS · 分组 — 跟随系统 · iOS 风格": the preset's name plus the two values it writes, so the dialog previews it. */
private fun visualPresetLabel(preset: VisualPreset): String {
    val theme = DesktopAppearance.entries.firstOrNull { it.name == preset.values[VisualPreferenceKeys.THEME] }?.title.orEmpty()
    val style = DesktopInterfaceStyle.entries.firstOrNull {
        it.name == preset.values[VisualPreferenceKeys.INTERFACE_STYLE]
    }?.title.orEmpty()
    return "${desktopText(preset.titleKey)} — $theme · $style"
}
