package com.bmscompanion.app.ui.components

import com.bmscompanion.app.ui.theme.hudGround
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.bringIntoViewRequester
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.Repo
import com.bmscompanion.app.ui.theme.Hud
import com.bmscompanion.app.ui.theme.ink
import com.bmscompanion.app.ui.theme.LocalExtra
import com.bmscompanion.app.ui.theme.Mono
import java.util.Locale

// ---------------- layout helpers ----------------

@Composable
fun isWide(): Boolean = LocalConfiguration.current.screenWidthDp >= 840

@Composable
fun isMedium(): Boolean = LocalConfiguration.current.screenWidthDp >= 600

/** Two-pane list/detail on wide screens; single pane otherwise (detail shown when selected). */
@Composable
fun ListDetail(
    selected: Boolean,
    list: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    emptyDetail: @Composable () -> Unit = { EmptyState("Select an item") },
    listWidth: Dp = 380.dp,
) {
    if (isWide()) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(listWidth).fillMaxHeight()) { list() }
            Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
            Box(Modifier.weight(1f).fillMaxHeight()) { if (selected) detail() else emptyDetail() }
        }
    } else {
        if (selected) detail() else list()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BmsTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (!Hud.onPaper) {
        // the Panel's top bar: a 52 dp row on the ground, the title engraved in capitals, a hairline under it
        Column(Modifier.fillMaxWidth().hudGround()) {
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Hud.TextDim) }
                else Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title.uppercase(Locale.US), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge, color = Hud.Text,
                    )
                    if (subtitle != null) Text(
                        subtitle, style = MaterialTheme.typography.labelMedium, color = Hud.TextDim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                actions()
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Hud.Outline))
        }
        return
    }
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelMedium, color = Hud.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Hud.Bg, scrolledContainerColor = Hud.Surface),
    )
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    // On a kneeboard there is no keyboard to reach: you are strapped in with a helmet on and a mouse. Tapping the
    // field opens one on the page, and physical keys keep working for anyone who has them.
    if (Hud.onPaper) {
        var typing by rememberSaveable { mutableStateOf(false) }
        val requester = remember { FocusRequester() }
        Column(Modifier.fillMaxWidth()) {
            SearchInput(value, onValueChange, placeholder, modifier.focusRequester(requester)) { typing = true }
            if (typing) {
                OnScreenKeyboard(
                    onKey = { c -> onValueChange(value + c); runCatching { requester.requestFocus() } },
                    onBackspace = { onValueChange(value.dropLast(1)); runCatching { requester.requestFocus() } },
                    onClear = { onValueChange(""); runCatching { requester.requestFocus() } },
                    onClose = { typing = false },
                )
            }
        }
        return
    }
    SearchInput(value, onValueChange, placeholder, modifier)
}

/**
 * A list's search field, pinned: put it in a Column above the list's `LazyColumn`, never inside it, so it stays at the
 * top however far the list is scrolled (the Reference section's lists). Filters and counts may scroll with the list.
 */
@Composable
fun PinnedSearchField(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    /** what sits beside the search (the Threats page's text links, review #30); under it where the list is narrow */
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    if (trailing == null) {
        Box(modifier.fillMaxWidth().hudGround().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
            SearchField(value, onValueChange, placeholder)
        }
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth().hudGround().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
        if (maxWidth >= 560.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SearchField(value, onValueChange, placeholder) }
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        } else {
            Column {
                SearchField(value, onValueChange, placeholder)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) { trailing() }
            }
        }
    }
}

/**
 * A link to another page (sign-off S1): the one link style of the app — the label in sentence case and the panel's dim
 * ink, ending in "›", lit to [Hud.Text] under the mouse; no frame, no brass (brass is selection and the one primary key).
 * [on] lights it with the option key's brass bar (a view switched on). 36 dp tall by mouse, 48 by finger.
 */
@Composable
fun TextLink(label: String, modifier: Modifier = Modifier, on: Boolean = false, onClick: () -> Unit) {
    val brass = Hud.Amber
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier.defaultMinSize(minHeight = if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 36.dp)
            .clip(RoundedCornerShape(2.dp))
            .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .drawBehind { if (on) drawRect(brass, Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())) }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (label.trimEnd().endsWith("›")) label else "$label ›",
            color = if (on || hovered) Hud.Text else Hud.TextDim, fontSize = 13.sp, maxLines = 1, softWrap = false,
        )
    }
}

@Composable
private fun SearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    // A tap always takes the field, whatever state the window's focus was left in by the page before. Coming back
    // from a screen that held the pointer used to leave this dead until the window was minimised and reopened.
    val requester = remember { FocusRequester() }
    if (!Hud.onPaper) {
        // the Panel's field: an inset plate with a key's edge, lit amber while it has the keyboard
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.fillMaxWidth()
                .focusRequester(requester)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            if (event.type == androidx.compose.ui.input.pointer.PointerEventType.Press) {
                                runCatching { requester.requestFocus() }
                            }
                        }
                    }
                }
                .onFocusChanged { if (it.isFocused) onFocused() },
            singleLine = true,
            placeholder = { Text(placeholder, color = Hud.TextFaint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Hud.TextDim) },
            trailingIcon = {
                if (value.isNotEmpty()) IconButton(onClick = { onValueChange("") }) { Icon(Icons.Default.Clear, "Clear", tint = Hud.TextDim) }
            },
            shape = RoundedCornerShape(3.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Hud.Surface2,
                unfocusedContainerColor = Hud.Surface2,
                focusedBorderColor = Hud.Amber,
                unfocusedBorderColor = Hud.OutlineStrong,
                cursorColor = Hud.Cyan,
            ),
        )
        return
    }
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth()
            .focusRequester(requester)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        // only a press: a mouse merely crossing the field must not take the keyboard
                        if (event.type == androidx.compose.ui.input.pointer.PointerEventType.Press) {
                            runCatching { requester.requestFocus() }
                        }
                    }
                }
            }
            .onFocusChanged { if (it.isFocused) onFocused() },
        singleLine = true,
        // one line, always: a long hint ("Name, ICAO, TACAN (75X), ILS or frequency") used to wrap in a narrow
        // column and leave that section with a search bar twice the height of the one on Home
        placeholder = { Text(placeholder, color = Hud.TextFaint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, null, tint = Hud.TextDim) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onValueChange("") }) { Icon(Icons.Default.Clear, "Clear", tint = Hud.TextDim) }
        },
        shape = hudRound(14),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Hud.Surface2,
            unfocusedContainerColor = Hud.Surface2,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Hud.Cyan,
        ),
    )
}

// ---------------- content blocks ----------------

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    accent: Color = Color.Unspecified,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    // On a kneeboard a card is not a card. A page of paper has no raised, rounded, tinted panels on it: it has a
    // heading, a rule under it and the figures. That also gives back the 16dp of padding and the gap between panels,
    // which is most of a small board.
    if (Hud.onPaper) {
        Column(modifier.fillMaxWidth().padding(bottom = 2.dp)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // no accent colour: on a printed page every heading is the same ink, and the rule under it does
                    // the separating that a tinted card used to do
                    Text(
                        title.uppercase(Locale.US),
                        style = LocalExtra.current.overline,
                        color = Hud.Text,
                        modifier = Modifier.weight(1f),
                    )
                    trailing?.invoke()
                }
                Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 5.dp).height(1.dp).background(Hud.Outline))
            }
            content()
        }
        return
    }
    // a section, not a card (the owner, 12-06: as professional as possible, cards not prominent): no box round it, the
    // content on the panel's own ground. Its heading is a thin band ([headBand], the owner, 12-31: a page must be
    // readable at a glance), the one strong thing on a page; no brass bar, which is what selection looks like.
    // a Setup section says where its settings are kept (review #27): the scope Setup placed it under, on this heading only
    val scope = com.bmscompanion.app.ui.screens.mission.LocalSettingScope.current
    Column(modifier.fillMaxWidth().padding(horizontal = 2.dp).padding(top = 2.dp, bottom = 10.dp)) {
        if (title != null) {
            Row(Modifier.fillMaxWidth().headBand().heightIn(min = 30.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                HeadingMark(accent)
                Text(title.uppercase(Locale.US), style = headingStyle(), color = Hud.Head, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
                trailing?.invoke()
                if (scope != null) com.bmscompanion.app.ui.screens.mission.ScopeTag(scope, Modifier.padding(start = 10.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        // the rows in it marked [bandRow] are shaded, every second one
        BandedRows(Modifier.padding(horizontal = if (title != null) 4.dp else 0.dp), bleed = if (title != null) 4.dp else 0.dp, marked = true) {
            if (scope != null) androidx.compose.runtime.CompositionLocalProvider(com.bmscompanion.app.ui.screens.mission.LocalSettingScope provides null) { content() }
            else content()
        }
    }
}

/**
 * A card that folds away. Give it a [rememberKey] and the fold is remembered for good — opened once, it is open the
 * next time the app starts, and folded again it stays folded. That is kept in the prefs file, which an update never
 * rewrites, so a pilot sets it once per device rather than once per version.
 */
@Composable
fun CollapsibleCard(
    title: String,
    initiallyOpen: Boolean = false,
    accent: Color = Color.Unspecified,
    preview: String? = null,
    rememberKey: String? = null,
    content: @Composable () -> Unit,
) {
    var open by rememberSaveable(title) {
        mutableStateOf(rememberKey?.let { Repo.getInt("open_$it", if (initiallyOpen) 1 else 0) == 1 } ?: initiallyOpen)
    }
    val toggle = {
        open = !open
        if (rememberKey != null) Repo.putInt("open_$rememberKey", if (open) 1 else 0)
    }
    // a fold another device opened or closed (MissionSync; the Mission section's folds only, MissionPrefs)
    if (rememberKey != null) androidx.compose.runtime.DisposableEffect(rememberKey) {
        val k = "open_$rememberKey"
        val r: () -> Unit = { open = Repo.getInt(k, if (initiallyOpen) 1 else 0) == 1 }
        com.bmscompanion.app.data.mission.PrefWatch.on(k, r)
        onDispose { com.bmscompanion.app.data.mission.PrefWatch.off(k, r) }
    }
    // a kneeboard keeps the fold as it was drawn up to 1.4.5; the screen draws the Panel's plate
    val paper = Hud.onPaper
    // on screen a section like SectionCard's (no box, no fill): the legend row folds, a rule under it
    Surface(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        color = if (paper) Hud.Surface else Color.Transparent,
        shape = RoundedCornerShape(if (paper) 16.dp else 0.dp),
        border = if (paper) BorderStroke(1.dp, Hud.Outline.copy(alpha = 0.6f)) else null,
    ) {
        Column {
            Row(
                if (paper) Modifier.fillMaxWidth().clickable(onClick = toggle).padding(horizontal = 16.dp, vertical = 14.dp)
                else Modifier.fillMaxWidth().padding(horizontal = 2.dp).headBand().clickable(onClick = toggle).heightIn(min = 34.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // (on screen no tick: a heading is a legend over a rule, never selection's brass bar)
                if (paper) {
                    Box(Modifier.size(width = 3.dp, height = 14.dp).background(if (accent.isSpecified) accent else Hud.Amber, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(8.dp))
                }
                if (paper) Text(title, style = MaterialTheme.typography.titleSmall, color = Color.Unspecified, modifier = Modifier.weight(1f))
                else {
                    HeadingMark(accent)
                    Text(title.uppercase(Locale.US), style = headingStyle(), color = Hud.Head, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
                }
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = Hud.TextDim)
            }
            if (!open && !preview.isNullOrBlank()) {
                Text(
                    facts(preview), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = toggle)
                        .padding(start = if (paper) 27.dp else 10.dp, end = if (paper) 16.dp else 10.dp, top = if (paper) 0.dp else 6.dp, bottom = if (paper) 14.dp else 8.dp),
                )
            }
            AnimatedVisibility(open, enter = fadeIn()) {
                if (paper) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { content() }
                else BandedRows(Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 10.dp), marked = true) { content() }
            }
        }
    }
}

/** Long text becomes a collapsible card (with a preview); short text stays a plain card. */
@Composable
fun TextCard(title: String, text: String?, accent: Color = Color.Unspecified, threshold: Int = 260, initiallyOpen: Boolean = false) {
    if (text.isNullOrBlank()) return
    if (text.length <= threshold) SectionCard(title, accent = accent) { Paragraph(text) }
    else CollapsibleCard(title, initiallyOpen = initiallyOpen, accent = accent, preview = text) { Paragraph(text) }
}

data class Stat(val label: String, val value: String?, val mono: Boolean = true, val color: Color? = null)

@Composable
fun StatGrid(stats: List<Stat>, minCell: Dp = 150.dp) {
    val visible = stats.filter { !it.value.isNullOrBlank() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = (maxWidth / minCell).toInt().coerceIn(2, 6)
        val rows = visible.chunked(cols)
        // three rows of figures or more: every second row shaded; fewer keep the hairline under each figure
        val banded = !Hud.onPaper && rows.size >= 3
        val body: @Composable () -> Unit = {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { s ->
                        // on screen a figure under its label with a hairline below (the overhaul: no tinted tiles); paper as before
                        Column(
                            if (Hud.onPaper) Modifier.weight(1f).background(Hud.Surface2, hudRound(10)).padding(horizontal = 10.dp, vertical = 8.dp)
                            else Modifier.weight(1f).then(if (banded) Modifier else Modifier.ruledRow()).padding(horizontal = 2.dp, vertical = 6.dp),
                        ) {
                            Text(s.label, style = MaterialTheme.typography.labelSmall, color = Hud.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                figures(s.value!!),
                                style = (if (s.mono) LocalExtra.current.mono else MaterialTheme.typography.bodyMedium).valueWeight(s.value),
                                color = s.color ?: Hud.Text,
                            )
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (banded) BandedRows { body() } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { body() }
    }
}

@Composable
fun KeyValueRow(label: String, value: String?, mono: Boolean = false, valueColor: Color = Hud.Text) {
    if (value.isNullOrBlank()) return
    Row(Modifier.bandRow().fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        // on screen the label takes 42 % of a narrow column and never more than 190 dp of a wide one: a value a hand's
        // width from its label is not read as its value
        if (Hud.onPaper) Text(label, style = MaterialTheme.typography.bodyMedium, color = Hud.TextDim, modifier = Modifier.weight(0.42f))
        else Text(label, style = labelStyle(), color = Hud.Label, modifier = Modifier.labelColumn(0.42f, 190.dp).padding(top = 1.dp, end = 10.dp))
        Text(
            figures(value),
            style = (if (mono) LocalExtra.current.mono.copy(fontSize = 14.sp) else MaterialTheme.typography.bodyMedium).valueWeight(value),
            color = valueColor,
            modifier = Modifier.weight(if (Hud.onPaper) 0.58f else 1f),
        )
    }
}

/** At most [share] of the room the row gives and at most [max]: the label's column of a [KeyValueRow]. */
private fun Modifier.labelColumn(share: Float, max: Dp): Modifier = layout { m, c ->
    val w = if (c.hasBoundedWidth) minOf((c.maxWidth * share).toInt(), max.roundToPx()) else max.roundToPx()
    val p = m.measure(c.copy(minWidth = w, maxWidth = w))
    layout(w, p.height) { p.place(0, 0) }
}

// ---------------- reading at a glance: heading, label, value, unit ----------------

/** A section heading's band on screen: a strip a shade off the ground with a rule along its foot, square, no box. */
fun Modifier.headBand(): Modifier = drawBehind {
    drawRect(Hud.Band)
    val h = 1.dp.toPx()
    drawRect(Hud.OutlineStrong, topLeft = Offset(0f, size.height - h), size = size.copy(height = h))
}

// ---------------- every second row shaded ----------------

/** What a child of a [BandedRows] or of a section says of itself: a row of the list ([row]), or a break in it. */
private class BandPart(val row: Boolean) : androidx.compose.ui.layout.ParentDataModifier {
    override fun androidx.compose.ui.unit.Density.modifyParentData(parentData: Any?): Any = this@BandPart
}

private val BAND_ROW = BandPart(true)
private val BAND_HEAD = BandPart(false)

/** Marks a row of values standing straight in a [SectionCard] or [CollapsibleCard]: the section shades every second one. */
fun Modifier.bandRow(): Modifier = this then BAND_ROW

/** Marks a child of [BandedRows] as a sub-heading, a rule, a note or a gap: not shaded, and the count starts again. */
fun Modifier.bandHead(): Modifier = this then BAND_HEAD

/** The shade of row [index] of a list whose rows are drawn one at a time (a LazyColumn): every second one. Not on paper. */
fun Modifier.rowBand(index: Int): Modifier = if (index % 2 == 0) this else drawBehind { if (!Hud.onPaper) drawRect(Hud.RowBand) }

/**
 * A list of values, one under the other, with every second row shaded so a value is read against its own label (the
 * owner, 12-31; one shade in the whole app, [Hud.RowBand], in place of hairlines). Each child is a row; one that draws
 * nothing is not counted, [bandHead] starts the count again, and a list of fewer than [least] rows stays plain. The shade
 * reaches [bleed] past both sides, to the edges of the section heading's band. With [marked] only the children marked
 * [bandRow] are rows: a section's own column, where anything may stand between them. On paper a plain column.
 */
@Composable
fun BandedRows(modifier: Modifier = Modifier, bleed: Dp = 4.dp, minRow: Dp = 26.dp, least: Int = 3, marked: Boolean = false, content: @Composable () -> Unit) {
    if (Hud.onPaper) { Column(modifier.fillMaxWidth()) { content() }; return }
    // where each shaded row begins and ends, written when the rows are measured and read when they are drawn
    val bands = remember { mutableStateOf(emptyList<Int>()) }
    val policy = remember(minRow, least, marked) { BandedPolicy(bands, minRow, least, marked) }
    androidx.compose.ui.layout.Layout(
        content,
        modifier.fillMaxWidth().drawBehind {
            val out = bleed.toPx()
            val ink = Hud.RowBand
            val at = bands.value
            for (i in 0 until at.size / 2) drawRect(
                ink, topLeft = Offset(-out, at[2 * i].toFloat()),
                size = androidx.compose.ui.geometry.Size(size.width + 2 * out, (at[2 * i + 1] - at[2 * i]).toFloat()),
            )
        },
        policy,
    )
}

/** A column that also says which of its rows are shaded. */
private class BandedPolicy(val bands: androidx.compose.runtime.MutableState<List<Int>>, val minRow: Dp, val fewest: Int, val marked: Boolean) : androidx.compose.ui.layout.MeasurePolicy {
    private fun isRow(data: Any?): Boolean = (data as? BandPart)?.row ?: !marked

    override fun androidx.compose.ui.layout.MeasureScope.measure(
        measurables: List<androidx.compose.ui.layout.Measurable>, constraints: androidx.compose.ui.unit.Constraints,
    ): androidx.compose.ui.layout.MeasureResult {
        val least = minRow.roundToPx()
        val tops = IntArray(measurables.size)
        val shade = ArrayList<Int>()
        var y = 0
        var n = 0
        var rows = 0
        val placed = measurables.mapIndexed { i, m ->
            // as a Column hands its children what is left of its height
            val left = if (constraints.hasBoundedHeight) (constraints.maxHeight - y).coerceAtLeast(0) else constraints.maxHeight
            val p = m.measure(androidx.compose.ui.unit.Constraints(maxWidth = constraints.maxWidth, maxHeight = left))
            tops[i] = y
            if (isRow(m.parentData)) {
                if (p.height > 0) {
                    val h = maxOf(p.height, least)
                    tops[i] = y + (h - p.height) / 2
                    if (n % 2 == 1) { shade += y; shade += y + h }
                    y += h
                    n++; rows++
                }
            } else if (p.height > 0) { y += p.height; n = 0 }
            p
        }
        val now: List<Int> = if (rows < fewest) emptyList() else shade
        if (now != bands.value) bands.value = now
        val w = if (constraints.hasBoundedWidth) constraints.maxWidth else placed.maxOfOrNull { it.width } ?: 0
        return layout(w.coerceAtLeast(constraints.minWidth), y.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placed.forEachIndexed { i, p -> p.placeRelative(0, tops[i]) }
        }
    }

    private fun androidx.compose.ui.layout.IntrinsicMeasureScope.tall(l: List<androidx.compose.ui.layout.IntrinsicMeasurable>, one: (androidx.compose.ui.layout.IntrinsicMeasurable) -> Int): Int =
        l.sumOf { m -> one(m).let { if (it > 0 && isRow(m.parentData)) maxOf(it, minRow.roundToPx()) else it } }

    override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int): Int =
        tall(measurables) { it.minIntrinsicHeight(width) }
    override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, width: Int): Int =
        tall(measurables) { it.maxIntrinsicHeight(width) }
    override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, height: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0
    override fun androidx.compose.ui.layout.IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<androidx.compose.ui.layout.IntrinsicMeasurable>, height: Int): Int =
        measurables.maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0
}

/** The heading legend on that band. */
@Composable
fun headingStyle(): TextStyle = LocalExtra.current.legend.copy(fontSize = 15.sp)

/** A label beside its value; its colour is [Hud.Label]. On paper the body style, as it was. */
@Composable
fun labelStyle(): TextStyle =
    if (Hud.onPaper) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium)

/** A small label's weight beside its value: medium on screen, as it was on paper. */
fun labelWeight(): FontWeight? = if (Hud.onPaper) null else FontWeight.Medium

/** A short value's weight where the style is set by hand: semi-bold on screen, as it was on paper. */
fun valueWeight(): FontWeight? = if (Hud.onPaper) null else FontWeight.SemiBold

/** A value's weight on screen: semi-bold, but a sentence stays regular, or a page of notes would be one bold block. */
fun TextStyle.valueWeight(value: String?): TextStyle =
    if (Hud.onPaper || (value?.length ?: 0) > 60) this else copy(fontWeight = FontWeight.SemiBold)

private val UNIT = Regex("(?<=[0-9])\\s?(ft|nm|kt|kts|lb|lbs|kg|km|m|sec|s|min|pph|G|gal|MHz|Hz|in|mm|°C|hPa|inHg)(?![A-Za-z0-9])")

private val WORD = Regex("[A-Za-z]{3,}")

/**
 * A figure with its units set back (regular, in the dim ink), so the number is what is seen. A value with a word in it
 * ("5 nm south of Osan") is a phrase and stays as it is, and so does paper.
 */
@Composable
fun figures(value: String): AnnotatedString {
    if (Hud.onPaper || value.length > 40) return AnnotatedString(value)
    val ink = Hud.TextDim
    return remember(value, ink) {
        if (WORD.containsMatchIn(UNIT.replace(value, ""))) AnnotatedString(value)
        else buildAnnotatedString {
            var at = 0
            UNIT.findAll(value).forEach { m ->
                append(value.substring(at, m.range.first))
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.Normal, fontSize = 0.92.em)) { append(m.value) }
                at = m.range.last + 1
            }
            append(value.substring(at))
        }
    }
}

/**
 * A line of facts ("Range: 24 nm · Guidance: SARH · ALIC 6") with each label in the label's ink and each value in the
 * text's, semi-bold, so a packed line can be scanned. A line with no "Label:" in it comes back as it is; so does paper.
 */
@Composable
fun facts(line: String): AnnotatedString {
    if (Hud.onPaper) return AnnotatedString(line)
    val label = Hud.Label
    val text = Hud.Text
    return remember(line, label, text) {
        val parts = line.split(" · ")
        if (parts.none { labelEnd(it) > 0 }) AnnotatedString(line)
        else buildAnnotatedString {
            parts.forEachIndexed { i, p ->
                if (i > 0) append(" · ")
                val c = labelEnd(p)
                if (c > 0) {
                    withStyle(SpanStyle(color = label, fontWeight = FontWeight.Medium)) { append(p.substring(0, c + 1)) }
                    withStyle(SpanStyle(color = text, fontWeight = FontWeight.SemiBold)) { append(p.substring(c + 1)) }
                } else append(p)
            }
        }
    }
}

/** Where a short "Label: value" has its colon, or -1: a sentence with a colon in it, or a time, is no label. */
private fun labelEnd(p: String): Int {
    val c = p.indexOf(": ")
    return if (c in 1..32 && p.length - c <= 60 && p.take(c).none { it == '.' || it == ',' }) c else -1
}

@Composable
fun Tag(text: String, color: Color = Hud.TextDim, filled: Boolean = false, modifier: Modifier = Modifier) {
    // printed, a tag is a word in a hairline box: the page is one ink, and a coloured pill is the most digital
    // thing on it
    // on screen (the overhaul): no coloured fill, a muted ink in a quiet hairline box; "filled" keeps its full ink
    val ink = if (Hud.onPaper) (if (filled) Hud.Text else Hud.TextDim) else if (filled) color else quietAccent(color)
    val corner = if (Hud.onPaper) RoundedCornerShape(6.dp) else RoundedCornerShape(2.dp)
    Box(
        modifier
            .clip(corner)
            .border(1.dp, if (Hud.onPaper) Hud.Outline else color.copy(alpha = if (filled) 0.5f else 0.3f), corner)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(text, color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagFlow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

/**
 * The A-Z strip down the side of a long list: the letter under your finger jumps the list there, and the letter you
 * are looking at is the one drawn brightest. Dragging runs through them without lifting off, which is the point of it
 * on a touchscreen — and with a mouse in a headset it beats flicking a scrollbar.
 *
 * [before] is how many rows the list draws before the data (a search field, a count line), so the jump lands right.
 */
@Composable
fun <T> BoxScope.AlphabetScrubber(
    items: List<T>,
    state: LazyListState,
    label: (T) -> String,
    before: Int = 0,
    modifier: Modifier = Modifier,
) {
    val firstRow = remember(items) {
        val found = LinkedHashMap<Char, Int>()
        // putIfAbsent is a JVM map method and does not exist in the browser build
        items.forEachIndexed { i, item -> initialOf(label(item)).let { c -> if (c !in found) found[c] = i } }
        found
    }
    if (firstRow.size < 4) return // a handful of rows finds itself
    val letters = firstRow.keys.toList()
    val scope = rememberCoroutineScope()
    var height by remember { mutableIntStateOf(0) }
    val current by remember(items, letters) {
        derivedStateOf {
            val row = (state.firstVisibleItemIndex - before).coerceIn(0, (items.size - 1).coerceAtLeast(0))
            items.getOrNull(row)?.let { initialOf(label(it)) }
        }
    }
    val jumpTo = { y: Float ->
        if (height > 0) {
            val letter = letters[((y / height) * letters.size).toInt().coerceIn(0, letters.lastIndex)]
            firstRow[letter]?.let { row -> scope.launch { state.scrollToItem(row + before) } }
        }
        Unit
    }
    Column(
        modifier.align(Alignment.CenterEnd).fillMaxHeight().width(26.dp).padding(vertical = 8.dp)
            .onSizeChanged { height = it.height }
            .pointerInput(letters, height) { detectTapGestures { jumpTo(it.y) } }
            .pointerInput(letters, height) { detectVerticalDragGestures { change, _ -> jumpTo(change.position.y) } },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEach { c ->
            val here = c == current
            Text(
                c.toString(),
                fontSize = if (here) 13.sp else 10.sp,
                fontWeight = if (here) FontWeight.Bold else FontWeight.Normal,
                color = if (here) Hud.Amber else Hud.TextFaint,
                maxLines = 1,
            )
        }
    }
}

/** The letter a row files under; anything not a letter files under #. */
private fun initialOf(label: String): Char {
    val c = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

/**
 * A keyboard drawn on the page, for a kneeboard in VR: the pilot has a mouse and no reachable keys. It types into the
 * search field above it, and closes with the tick. Physical typing keeps working the whole time.
 */
@Composable
private fun OnScreenKeyboard(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val rows = listOf("1234567890", "QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM-")
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(hudRound(10))
            .background(Hud.Surface2).border(1.dp, Hud.Outline, hudRound(10)).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { c -> Key(c.toString(), Modifier.weight(1f)) { onKey(c) } }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Key("space", Modifier.weight(3f)) { onKey(' ') }
            Key("del", Modifier.weight(1f), onClick = onBackspace)
            Key("clear", Modifier.weight(1.4f), onClick = onClear)
            Key("done", Modifier.weight(1.4f), accent = true, onClick = onClose)
        }
    }
}

@Composable
private fun Key(label: String, modifier: Modifier = Modifier, accent: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (accent) Hud.tint(Hud.Amber, 0.25f) else Hud.Surface)
            .border(1.dp, Hud.Outline.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        color = Hud.Text,
        fontSize = if (label.length > 1) 11.sp else 15.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

@Composable
fun <T> ChipRow(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T?) -> Unit,
    allLabel: String? = "All",
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    modifier: Modifier = Modifier,
) {
    // A kneeboard shows one list and the means to find something in it. Narrowing by category is planning-room work
    // you did before you strapped in, and every row of chips is a row of the board not showing the list.
    if (Hud.onPaper) return
    val scroll = rememberScrollState()
    Row(
        // a row longer than its room scrolls under a 24 dp fade at its end (the review, #30), never cut mid-word
        modifier.fillMaxWidth()
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (scroll.value < scroll.maxValue) {
                    val w = 24.dp.toPx().coerceAtMost(size.width)
                    drawRect(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(Color.Black, Color.Transparent), startX = size.width - w, endX = size.width,
                        ),
                        topLeft = androidx.compose.ui.geometry.Offset(size.width - w, 0f),
                        size = androidx.compose.ui.geometry.Size(w, size.height),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                }
            }
            .horizontalScroll(scroll).padding(contentPadding),
        // (an option key carries 6 dp of air each side: 12 dp between two legends)
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (allLabel != null) HudChip(allLabel, selected == null) { onSelect(null) }
        options.forEach { o -> HudChip(label(o), selected == o) { onSelect(if (selected == o && allLabel != null) null else o) } }
    }
}

/**
 * The option key (the review, 2.6): one of several, drawn as the page key is — a legend in condensed capitals at 13 sp
 * with no box and no fill; the one chosen has its legend lit and a 2 dp brass bar beneath it, the others are dim (lit
 * under the mouse). 36 dp high by mouse, 44 by finger. Every chip row of the app is this one control. A kneeboard keeps
 * the chip it always had.
 */
@Composable
fun HudChip(text: String, selected: Boolean, onClick: () -> Unit) {
    if (!Hud.onPaper) {
        OptionKey(text, selected, onClick = onClick)
        return
    }
    val paper = true
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, maxLines = 1) },
        // the Panel's chip is a key: square, an edge and no fill; lit = a neutral plate, a brighter legend, a brass edge
        // (no hue fills: the owner wants the panel muted)
        shape = if (paper) FilterChipDefaults.shape else RoundedCornerShape(3.dp),
        colors = FilterChipDefaults.filterChipColors(
            // printed, a dim grey on a cream chip on a cream page is three shades of nothing: ink and a tinted chip
            containerColor = if (paper) Hud.Surface3 else Color.Transparent,
            labelColor = if (paper) Hud.Text else Hud.TextDim,
            selectedContainerColor = if (paper) Hud.Amber.copy(alpha = 0.22f) else Hud.Surface2,
            selectedLabelColor = if (paper) Hud.Amber else Hud.Text,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = selected,
            borderColor = if (paper) Hud.Outline else Hud.OutlineStrong, selectedBorderColor = Hud.Amber.copy(alpha = if (paper) 0.6f else 0.7f),
        ),
    )
}

/**
 * A toggle (the review, 2.6): a lamp and a label, no frame. On: a filled lamp in the legend's ink and the label lit;
 * off: a hollow lamp and a dim label. 36 dp high by mouse, 44 by finger (Night and My jet on the Taxi page).
 */
@Composable
fun LampToggle(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    // the light panel's legend ink is nearly black, and a black lamp reads as a dead one: olive for on there
    val lamp = if (Hud.screenLight) (if (on) Hud.Green else Hud.TextDim) else if (on) Hud.Text else Hud.TextFaint
    Row(
        modifier
            .height(if (com.bmscompanion.app.data.Platform.touchFirst) 44.dp else 36.dp)
            .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, role = androidx.compose.ui.semantics.Role.Switch, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(if (on) lamp else Color.Transparent).border(1.dp, lamp, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(8.dp))
        Text(
            label.uppercase(Locale.US), style = LocalExtra.current.legend.copy(fontSize = 13.sp),
            color = if (on || hovered) Hud.Text else Hud.TextDim, maxLines = 1, softWrap = false,
        )
    }
}

/**
 * The option key itself ([HudChip] on a screen). [enabled] false draws it faint and takes no press. [modifier] goes on
 * the key's cell, so a row may weigh it.
 */
@Composable
fun OptionKey(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val ink = when {
        !enabled -> Hud.TextFaint
        selected || hovered -> Hud.Text
        else -> Hud.TextDim
    }
    val bar = Hud.Amber
    val height = if (com.bmscompanion.app.data.Platform.touchFirst) 44.dp else 36.dp
    Box(
        modifier
            .height(height)
            .drawBehind {
                if (selected) {
                    val h = 2.dp.toPx()
                    drawRect(bar, topLeft = Offset(0f, size.height - h), size = size.copy(height = h))
                }
            }
            .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, enabled = enabled, role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(Locale.US), style = LocalExtra.current.legend.copy(fontSize = 13.sp), color = ink,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AssetImage(path: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit, sample: Int = 1, placeholder: @Composable () -> Unit = {}) {
    val bmp by produceState<android.graphics.Bitmap?>(null, path) { value = path?.let { Repo.bitmap(it, sample) } }
    val b = bmp
    if (b != null) {
        Image(b.asImageBitmap(), null, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier) { placeholder() }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Hud.Green, strokeWidth = 2.dp) }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier.fillMaxSize()) {
    if (Hud.onPaper) {
        Box(modifier.padding(32.dp), contentAlignment = Alignment.Center) {
            Text(text, color = Hud.TextFaint, style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    // the Panel's empty state: a centred plate with an unlit lamp over the sentence
    Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 440.dp)
                .background(Hud.Surface, RoundedCornerShape(4.dp))
                .border(1.dp, Hud.Outline, RoundedCornerShape(4.dp))
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Lamp(Hud.TextFaint, on = false)
            Text(text, color = Hud.TextDim, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun FavoriteButton(id: String) {
    val favs by Repo.favorites.collectAsState()
    val on = id in favs
    IconButton(onClick = { Repo.toggleFavorite(id) }) {
        Icon(if (on) Icons.Default.Star else Icons.Default.StarBorder, "Favorite", tint = if (on) Hud.Amber else Hud.TextDim)
    }
}

@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean = false,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)?,
) {
    val paper = Hud.onPaper
    val bar = Hud.Amber
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                when {
                    !selected -> Modifier
                    paper -> Modifier.background(Hud.Amber.copy(alpha = 0.10f))
                    // the Panel: selection is the thin brass bar at the row's left and nothing else (no plate, no fill)
                    else -> Modifier.drawBehind { drawRect(bar, size = size.copy(width = 2.dp.toPx())) }
                },
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) // null: a row that leads nowhere
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (selected && paper) Hud.Amber else Hud.Text)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Hud.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
    }
}

@Composable
fun GroupHeader(text: String, count: Int? = null) {
    val paper = Hud.onPaper
    Column(Modifier.fillMaxWidth().hudGround()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text.uppercase(Locale.US), style = LocalExtra.current.overline, color = if (paper) Hud.Green else Hud.Head, modifier = Modifier.weight(1f))
            if (count != null) Text("$count", style = LocalExtra.current.monoSmall, color = if (paper) Hud.TextFaint else Hud.TextDim)
        }
        // the Panel: an engraved legend over a hairline
        if (!paper) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Hud.Outline))
    }
}

@Composable
fun Thumb(pic: String?, modifier: Modifier = Modifier.size(width = 64.dp, height = 36.dp)) {
    Box(modifier.clip(RoundedCornerShape(if (Hud.onPaper) 6.dp else 2.dp)).background(Hud.Surface2)) {
        AssetImage(Repo.tacrefImagePath(pic), Modifier.fillMaxSize(), ContentScale.Crop, sample = 2)
    }
}

@Composable
fun Divider() = HorizontalDivider(color = Hud.Outline.copy(alpha = 0.5f))

@Composable
fun Paragraph(text: String?, color: Color = Hud.Text) {
    if (text.isNullOrBlank()) return
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, lineHeight = 21.sp)
}

@Composable
fun ContentColumn(modifier: Modifier = Modifier, maxWidth: Dp = 980.dp, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = maxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

// ---------------- Panel keys and lamps ----------------

/**
 * A lamp: an 8 dp square in [color], ringed by the same colour at 25 % while [on]; unlit it is a grey square with no
 * ring. A lamp is never the only signal: put a word beside it.
 */
@Composable
fun Lamp(color: Color, on: Boolean = true, modifier: Modifier = Modifier) {
    Box(
        modifier.size(12.dp)
            .then(if (on) Modifier.border(2.dp, color.copy(alpha = 0.25f), RoundedCornerShape(4.dp)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(8.dp).background(if (on) color else Hud.TextFaint, RoundedCornerShape(2.dp)))
    }
}

/** The widest a key is drawn (the review, 2.6): a key that filled a desktop's width read as a banner, not a key. */
val KEY_MAX_WIDTH: Dp = 320.dp

/**
 * The primary key: quiet, never a solid fill (the owner, 12-06: professional and military) — a brass edge and a brass
 * legend on the panel's own ground, the plate's grey under the mouse, 3 dp corners (the review, 2.6). Material 3's
 * [androidx.compose.material3.Button] with its parameters in the same names and order, so a call site switches by a
 * rename. One per screen. At most [KEY_MAX_WIDTH] wide, even asked to fill; the legend's capitals sit on the key's
 * middle (labelLarge is set caps-centred, Theme.kt).
 */
@Composable
fun KeyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(3.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = Color.Transparent, contentColor = Hud.Amber,
        disabledContainerColor = Color.Transparent, disabledContentColor = Hud.TextFaint,
    ),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = BorderStroke(1.dp, if (enabled) Hud.Amber.ink(0.8f) else Hud.Outline),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val capped = Modifier.widthIn(max = KEY_MAX_WIDTH).then(modifier)
    androidx.compose.material3.Button(
        onClick = onClick,
        modifier = if (hovered && enabled) capped.clip(shape).background(Hud.Surface3) else capped,
        enabled = enabled, shape = shape, colors = colors,
        elevation = elevation, border = border, contentPadding = contentPadding, interactionSource = source,
    ) { ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() } }
}

/**
 * Every other key: transparent, a 1 dp [Hud.OutlineStrong] edge, legend in [Hud.Text], [Hud.Surface3] under the
 * mouse. Material 3's [androidx.compose.material3.OutlinedButton] with its parameters in the same names and order.
 */
@Composable
fun KeyOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(3.dp),
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(contentColor = Hud.Text),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = BorderStroke(1.dp, if (enabled) Hud.OutlineStrong else Hud.Outline),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val capped = Modifier.widthIn(max = KEY_MAX_WIDTH).then(modifier)
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        modifier = if (hovered && enabled) capped.clip(shape).background(Hud.Surface3) else capped,
        enabled = enabled, shape = shape, colors = colors,
        elevation = elevation, border = border, contentPadding = contentPadding, interactionSource = source,
    ) { ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() } }
}

/**
 * A setting with a consequence, as a two-position switch (the review, 2.6): two labelled positions in one 1 dp
 * [Hud.OutlineStrong] frame, 28 dp high (a 48 dp cell by finger); the position in force has its legend lit and a 2 dp
 * brass bar along its foot, the other is dim. No sliding thumb: Material's pill was the brightest thing on a settings
 * page. A press on a position sets it. Material's [androidx.compose.material3.Switch] on paper. Replaces `Switch` on
 * screen skins: `PanelSwitch(checked, onCheckedChange, enabled = …)`.
 */
@Composable
fun PanelSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    off: String = "Off",
    on: String = "On",
) {
    if (Hud.onPaper) {
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
        return
    }
    TwoPosition(off, on, second = checked, modifier = modifier, enabled = enabled && onCheckedChange != null) { onCheckedChange?.invoke(it) }
}

/**
 * Two labelled positions in one frame ([PanelSwitch], and any two-way choice such as MAG / TRUE): [second] says which
 * is in force; [onPick] is told the position pressed (false = the first). Legends in condensed capitals, caps-centred.
 */
@Composable
fun TwoPosition(
    first: String,
    secondLabel: String,
    second: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onPick: (Boolean) -> Unit,
) {
    val cell = if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 28.dp
    val frame = Hud.OutlineStrong
    val faint = Hud.Outline
    Box(modifier.height(cell), contentAlignment = Alignment.Center) {
        Row(
            Modifier.height(28.dp).clip(RoundedCornerShape(3.dp))
                .border(1.dp, if (enabled) frame else faint, RoundedCornerShape(3.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwitchPosition(first, !second, enabled) { if (second) onPick(false) }
            Box(Modifier.width(1.dp).fillMaxHeight().background(if (enabled) frame else faint))
            SwitchPosition(secondLabel, second, enabled) { if (!second) onPick(true) }
        }
    }
}

@Composable
private fun SwitchPosition(label: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val bar = Hud.Amber
    val ink = when {
        !enabled -> Hud.TextFaint
        active -> Hud.Text
        else -> Hud.TextDim
    }
    Box(
        Modifier.fillMaxHeight().widthIn(min = 40.dp)
            .drawBehind {
                if (active && enabled) {
                    // on the light panel the bar alone did not tell the chosen half at arm's length: a neutral plate too
                    if (Hud.screenLight) drawRect(Hud.Surface3)
                    val h = 2.dp.toPx()
                    drawRect(bar, topLeft = Offset(0f, size.height - h), size = size.copy(height = h))
                }
            }
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label.uppercase(Locale.US), style = LocalExtra.current.legend.copy(fontSize = 12.sp), color = ink, maxLines = 1, softWrap = false)
    }
}

/** One key of [PageKeys]: its legend (set in capitals), an icon or none, and whether it is the page shown or locked. */
class PageKey(
    val label: String,
    val icon: ImageVector?,
    val selected: Boolean,
    val locked: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * A row of page keys, flat on the ground over one hairline (no plate, no pills: the owner wants the panel quiet): the
 * page shown has its legend lit (no icons: the legend is the control) and a thin brass bar along its foot; the others are dim; a locked one is faint
 * with a lock. [equalWidths] shares the width between the keys (a phone); otherwise each key takes its legend's width
 * and the row scrolls sideways when it is too narrow. [trailing] goes after the keys (link keys).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PageKeys(
    items: List<PageKey>,
    modifier: Modifier = Modifier,
    equalWidths: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val keyHeight = if (com.bmscompanion.app.data.Platform.touchFirst) 44.dp else 40.dp
    val rule = Hud.Outline
    Row(
        modifier.drawBehind {
            val h = 1.dp.toPx()
            drawRect(rule, topLeft = Offset(0f, size.height - h), size = size.copy(height = h))
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .then(if (equalWidths) Modifier.weight(1f) else Modifier.weight(1f, fill = false))
                .height(keyHeight)
                .then(if (equalWidths) Modifier else Modifier.horizontalScroll(rememberScrollState())),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { k ->
                // a row that scrolls brings the lit key into view (a phone's Reference keys)
                val req = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
                if (!equalWidths && k.selected) androidx.compose.runtime.LaunchedEffect(Unit) { req.bringIntoView() }
                PageKeyCell(
                    k, (if (equalWidths) Modifier.weight(1f) else Modifier).bringIntoViewRequester(req),
                    tight = equalWidths,
                )
            }
        }
        trailing()
    }
}

@Composable
private fun PageKeyCell(k: PageKey, modifier: Modifier, tight: Boolean = false) {
    val ink = when {
        k.locked -> Hud.TextFaint
        k.selected -> Hud.Text
        else -> Hud.TextDim
    }
    val iconInk = ink
    val bar = Hud.Amber
    Row(
        modifier
            .fillMaxHeight()
            .then(
                if (k.selected) Modifier.drawBehind {
                    val h = 2.dp.toPx()
                    drawRect(bar, topLeft = Offset(0f, size.height - h), size = size.copy(height = h))
                } else Modifier,
            )
            .clickable(onClick = k.onClick)
            // (keys sharing a phone's width keep only a little air, so five legends fit without an ellipsis)
            .padding(horizontal = if (tight) 3.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        // a page key is its legend alone (the review, 2.7): [PageKey.icon] is kept for callers, never drawn
        if (k.locked) {
            Icon(Icons.Default.Lock, null, tint = iconInk, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            k.label.uppercase(Locale.US), style = LocalExtra.current.legend, color = ink,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------- formatting ----------------
object Fmt {
    fun num(v: Double?, digits: Int = 0): String? = v?.let { if (digits == 0) String.format(Locale.US, "%,d", Math.round(it)) else String.format(Locale.US, "%,.${digits}f", it) }
    fun num(v: Int?): String? = v?.let { String.format(Locale.US, "%,d", it) }
    fun ft(v: Double?) = num(v)?.let { "$it ft" }
    fun ft(v: Int?) = num(v)?.let { "$it ft" }
    fun lbs(v: Double?) = num(v)?.let { "$it lb" }
    fun kts(v: Double?) = num(v)?.let { "$it kt" }
    fun nm(v: Double?) = v?.let { (if (it % 1.0 == 0.0) num(it) else num(it, 1)) + " nm" }
    fun hdg(v: Double) = String.format(Locale.US, "%03d°", (Math.round(v).toInt() % 360 + 360) % 360)
    fun titleCase(s: String) = s.lowercase(Locale.US).split('_', ' ').joinToString(" ") { it.replaceFirstChar { c -> c.titlecase(Locale.US) } }
}


/** A key drawn by hand (a link "›", an empty page's action): a 3 dp hairline box and no fill (the overhaul). */
fun Modifier.quietKey(): Modifier = clip(RoundedCornerShape(3.dp)).border(1.dp, Hud.OutlineStrong, RoundedCornerShape(3.dp))

/**
 * A flat list row (the overhaul): a hairline under it and, when [marked] (yours, the one shown), a thin brass bar down
 * its left edge — never a tinted or boxed row. Reads the skin at draw time.
 */
fun Modifier.ruledRow(marked: Boolean = false): Modifier = drawBehind {
    drawLine(Hud.Outline, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f)
    if (marked) drawRect(Hud.Amber.ink(0.85f), topLeft = Offset.Zero, size = size.copy(width = 2.dp.toPx()))
}

/**
 * A chosen row or key without a hairline under it (the overhaul, 2.6): a thin brass bar down its left edge, or along
 * its foot with [foot] (a key in a row of keys) — never a tinted fill. Nothing when not [on]. Reads the skin at draw time.
 */
fun Modifier.markBar(on: Boolean, foot: Boolean = false): Modifier = if (!on) this else drawBehind {
    val t = 2.dp.toPx()
    if (foot) drawRect(Hud.Amber, topLeft = Offset(0f, size.height - t), size = size.copy(height = t))
    else drawRect(Hud.Amber.ink(0.85f), topLeft = Offset.Zero, size = size.copy(width = t))
}

/**
 * A chosen row that is also drawn on a kneeboard: on paper the tint it always had ([paperTint]), on screen [markBar].
 */
fun Modifier.markRow(on: Boolean, paperTint: androidx.compose.ui.graphics.Color = Hud.Amber.copy(alpha = 0.12f)): Modifier =
    if (Hud.onPaper) background(if (on) paperTint else androidx.compose.ui.graphics.Color.Transparent) else markBar(on)

/**
 * A card's accent as the plate's small square shows it: mixed most of the way to the panel's grey, so a page of cards
 * reads as one quiet panel rather than a row of colours (the owner, 12-06: professional and military, never colourful).
 */
fun quietAccent(accent: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.lerp(accent, Hud.TextFaint, 0.3f)

/**
 * A section heading's colour on screen (the owner, 12-06: some colour, never vibrant): a 6 dp square of the section's
 * ink before the legend — a square, never a bar, so it is not taken for selection's brass bar — and nothing when the
 * section named no colour.
 */
@Composable
internal fun HeadingMark(accent: Color) {
    if (!accent.isSpecified) return
    Box(Modifier.padding(end = 9.dp).size(6.dp).background(androidx.compose.ui.graphics.lerp(accent, Hud.TextFaint, 0.15f)))
}

/**
 * Sub-pages of a page (sign-off M7): a row of [OptionKey]s — the tier under the page keys, never above them: 13 sp
 * condensed capitals, no hairline of its own, the brass bar under the one shown. One style for Airfields/Navaids/Radio,
 * Arsenal's two lists, HOTAS's controls, Comms & Brevity and HARM & RWR. Scrolls sideways when it does not fit (a phone).
 */
@Composable
fun SubTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, l -> OptionKey(l, selected == i) { onPick(i) } }
    }
}

/**
 * The one zoom key (the overhaul, S5): the Taxi page's outlined square — dark ground, a dim hairline, the glyph in
 * plain ink, never a brass or tinted fill — for the theater maps, the taxi chart and the chart viewer alike. A key
 * that cannot act now (zoomed right out) keeps its frame with a faint glyph. 48 dp by finger, as every finger target.
 */
@Composable
fun SquareZoomKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    size: androidx.compose.ui.unit.Dp = if (com.bmscompanion.app.data.Platform.touchFirst) 48.dp else 36.dp,
    enabled: Boolean = true,
    ground: androidx.compose.ui.graphics.Color = Hud.Bg,
    ink: androidx.compose.ui.graphics.Color = Hud.Text,
    line: androidx.compose.ui.graphics.Color = Hud.TextDim,
    /** lit (the map's locate key while it follows the jet): the glyph in brass and the brass bar under it */
    on: Boolean = false,
    onClick: () -> Unit,
) { com.bmscompanion.app.ui.theme.Steady {
    val brass = Hud.Amber
    androidx.compose.foundation.layout.Box(
        Modifier.size(size).clip(hudRound(8))
            .background(ground.copy(alpha = 0.88f))
            .border(1.dp, line.copy(alpha = 0.5f), hudRound(8))
            .drawBehind { if (on) drawRect(brass, Offset(0f, this.size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(this.size.width, 2.dp.toPx())) }
            .then(if (enabled) Modifier.clickable(onClickLabel = description, onClick = onClick) else Modifier),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.material3.Icon(icon, description, tint = if (!enabled) Hud.TextFaint else if (on) brass else ink, modifier = Modifier.size(size * 0.5f))
    }
} }

/**
 * A page's scroll that comes back to where it was after a page opened from it (1.5.1). A plain `rememberScrollState`
 * remembers the figure, but a page whose link or pictures come back a moment later is short until then (it may even be
 * tall for one frame first), and the short page cuts the figure down: going back from a large preview landed far above
 * the place it was opened from. Here the page keeps the height it needs for that place for its first five seconds, so
 * nothing is cut and nothing jumps; after that its own height counts again. Put it where `verticalScroll` would stand.
 */
@Composable
fun Modifier.keptVerticalScroll(): Modifier {
    val s = androidx.compose.foundation.rememberScrollState()
    val start = androidx.compose.runtime.remember { s.value }
    var hold by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(start > 0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (hold) { kotlinx.coroutines.delay(5_000); hold = false } }
    return this.verticalScroll(s).layout { m, c ->
        val p = m.measure(c)
        // the least height a scrolled child is given is the room it scrolls in
        val h = if (hold) maxOf(p.height, start + c.minHeight) else p.height
        layout(p.width, h) { p.place(0, 0) }
    }
}
