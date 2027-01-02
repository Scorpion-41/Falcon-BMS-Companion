package com.bmscompanion.app.ui.screens.mission

import androidx.compose.foundation.layout.width
import com.bmscompanion.app.ui.components.ruledRow
import com.bmscompanion.app.ui.theme.hudRound
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bmscompanion.app.data.FileFilter
import com.bmscompanion.app.data.PcFiles
import com.bmscompanion.app.data.mission.ImportCandidate
import com.bmscompanion.app.data.mission.ImportProgress
import com.bmscompanion.app.data.mission.LinkState
import com.bmscompanion.app.data.mission.MissionLink
import com.bmscompanion.app.data.mission.TheaterImportState
import com.bmscompanion.app.ui.components.SectionCard
import com.bmscompanion.app.ui.theme.Hud
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * **Theaters** (after 1.4.4; Setup, every device): every theater of the PC's Falcon BMS, and for one the app does not
 * ship, **Import** — the PC builds its data (airports, radios, map pictures, borders, ground charts, aircraft and
 * weapons) from its own Falcon BMS files, read only, into the program's folder (`ImportJob` on the PC). An imported
 * theater can be imported again (offered when its files changed), removed, and its last import's log saved as a zip
 * for the developer. The theaters the app ships are only counted.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TheaterImportCard() {
    val info by MissionLink.info.collectAsState()
    val link by MissionLink.state.collectAsState()
    val linked = link is LinkState.Online && info != null
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<TheaterImportState?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // why the last press came to nothing: kept until the next one (the reading every 20 s clears only its own)
    var refused by remember { mutableStateOf<String?>(null) }
    var said by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<ImportCandidate?>(null) }

    suspend fun read() {
        val a = MissionLink.theaterImports()
        a.value?.let { state = it; error = null } ?: run { if (state == null) error = a.error }
    }
    fun act(body: suspend () -> String?) {
        scope.launch {
            refused = null; said = null
            refused = body()
            read()
        }
    }
    // read on show; every 1.5 s while an import runs, every 20 s otherwise (another device may start one)
    LaunchedEffect(linked, info?.bms?.baseDir) {
        if (!linked) return@LaunchedEffect
        while (true) {
            com.bmscompanion.app.data.AppVisible.await()
            read()
            delay(if (state?.job?.running == true) 1_500 else 20_000)
        }
    }

    SectionCard("Theaters", accent = Hud.Green) {
        Text(
            "A theater Falcon BMS has and the app does not ship can be imported from the PC's own files: airports, radios, maps, borders, ground charts, aircraft and weapons. " +
                "Nothing in the Falcon BMS folder changes; the data is kept in the program's own folder and can be removed.",
            color = Hud.TextDim, fontSize = 12.sp, lineHeight = 16.sp,
        )
        Spacer(Modifier.height(6.dp))
        val s = state
        when {
            !linked -> Text("Link this device to BMS Companion on the PC to import theaters: it builds them from its Falcon BMS.", color = Hud.TextDim, fontSize = 12.sp, lineHeight = 16.sp)
            s == null -> Text(error ?: "Reading…", color = if (error != null) Hud.Red else Hud.TextDim, fontSize = 12.sp)
            else -> {
                s.note?.let { Text(it, color = Hud.Caution, fontSize = 12.sp, lineHeight = 16.sp) }
                s.job?.let { j -> JobBox(j) { act { MissionLink.cancelImport().error } } }
                val running = s.job?.running == true
                val own = s.theaters.filter { it.status != ImportCandidate.BUILT_IN }
                if (own.isEmpty() && s.note == null) Text("Every theater of this Falcon BMS comes with the app.", color = Hud.TextDim, fontSize = 12.sp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    for (c in own) CandidateRow(
                        c, enabled = !running, hasLog = s.job?.let { !it.running && it.theater == c.name } == true,
                        onImport = { act { MissionLink.startImport(c.name).error } },
                        onRemove = { removing = c },
                        onSaveLog = {
                            act {
                                val f = PcFiles.save("Save the import log", "@documents", "BMS Companion import - ${c.id}.zip", listOf(FileFilter("Zip file", "zip")), defaultExt = "zip")
                                    ?: return@act null
                                val a = MissionLink.saveImportLog(c.id, f.path)
                                said = a.value?.path?.let { "Log saved: $it" }
                                a.error
                            }
                        },
                    )
                }
            }
        }
        (refused ?: error?.takeIf { state != null })?.let { Text(it, color = Hud.Red, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp)) }
            ?: said?.let { Text(it, color = Hud.Green, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp)) }
    }

    removing?.let { c ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${c.name}?") },
            text = { Text("The data the import made is deleted from the PC (and from the devices at their next link). Falcon BMS is not touched; the theater can be imported again.", fontSize = 13.sp) },
            confirmButton = { com.bmscompanion.app.ui.components.KeyButton({ removing = null; act { MissionLink.removeImport(c.id).error } }) { Text("REMOVE") } },
            dismissButton = { com.bmscompanion.app.ui.components.KeyOutlinedButton({ removing = null }) { Text("CANCEL") } },
            containerColor = Hud.Surface,
        )
    }
}

private fun clock(s: Int): String = if (s < 60) "${s} s" else "${s / 60} min ${(s % 60).toString().padStart(2, '0')} s"

@Composable
private fun JobBox(j: ImportProgress, onCancel: () -> Unit) {
    // flat (the overhaul): a lamp and the state, a hairline under; the bar with its %, time so far and time left kept
    val color = when (j.ok) { null -> Hud.Text; true -> Hud.Green; false -> Hud.Red }
    Column(Modifier.fillMaxWidth().ruledRow().padding(horizontal = 4.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.bmscompanion.app.ui.components.Lamp(color)
            Spacer(Modifier.width(8.dp))
            Text(
                when (j.ok) { null -> "Importing ${j.theater}"; true -> "${j.theater} imported"; false -> "${j.theater}: import stopped" },
                color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f),
            )
            if (j.running) SetupKey("Cancel", onClick = onCancel)
        }
        if (j.running) {
            Text(
                "Step ${j.step + 1} of ${j.steps.coerceAtLeast(1)}: ${j.stage}" + (if (j.total > 0) " · ${j.done} of ${j.total}" else ""),
                color = Hud.TextDim, fontSize = 12.sp,
            )
            // the PC weighs each stage by what it usually takes; an older PC gives steps only
            val share = if (j.percent >= 0) j.percent / 100f
                else if (j.steps > 0) (j.step + (if (j.total > 0) j.done.toFloat() / j.total else 0f)) / j.steps else 0f
            val shown by androidx.compose.animation.core.animateFloatAsState(share.coerceIn(0f, 1f), label = "import")
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(1.dp)).background(Hud.Surface3).border(1.dp, Hud.Outline, RoundedCornerShape(1.dp))) {
                    Box(Modifier.fillMaxWidth(shown).height(6.dp).background(Hud.Amber))
                }
                Text("${(share * 100).toInt()} %", color = Hud.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = com.bmscompanion.app.ui.theme.Mono, modifier = Modifier.padding(start = 10.dp))
            }
            if (j.percent >= 0) Text(
                "${clock(j.elapsedS)} so far" + (if (j.leftS >= 0) " · about ${clock(j.leftS)} left" else ""),
                color = Hud.TextFaint, fontSize = 11.sp,
            )
            if (j.line.isNotBlank()) Text(j.line, color = Hud.TextFaint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            j.error?.let { Text(it, color = Hud.TextDim, fontSize = 12.sp, lineHeight = 16.sp) }
            if (j.ok == true && j.elapsedS > 0) Text("Took ${clock(j.elapsedS)}.", color = Hud.TextFaint, fontSize = 11.sp)
        }
    }
    Spacer(Modifier.height(6.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateRow(c: ImportCandidate, enabled: Boolean, hasLog: Boolean, onImport: () -> Unit, onRemove: () -> Unit, onSaveLog: () -> Unit) {
    val imported = c.status == ImportCandidate.IMPORTED || c.status == ImportCandidate.CHANGED
    // a flat ruled row (the overhaul), the theater BMS is on marked by the brass bar
    Column(Modifier.fillMaxWidth().ruledRow(marked = c.current).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Row {
            Text(c.name, color = Hud.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (imported) com.bmscompanion.app.ui.screens.ImportedMark(Modifier.padding(start = 6.dp).align(Alignment.CenterVertically))
            Spacer(Modifier.size(8.dp))
            val (tag, col) = when (c.status) {
                ImportCandidate.IMPORTED -> "IMPORTED" to Hud.Green
                ImportCandidate.CHANGED -> "CHANGED SINCE" to Hud.Caution
                ImportCandidate.UNAVAILABLE -> "NOT INSTALLED" to Hud.TextFaint
                else -> "NOT IN THE APP" to Hud.TextDim
            }
            Text(tag, color = col, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            if (c.current) { Spacer(Modifier.size(8.dp)); Text("BMS IS ON IT", color = Hud.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        }
        val facts = listOfNotNull(
            c.sharesTerrainWith?.let { "flies $it's terrain" },
            c.importedAt?.let { "imported ${it.take(16).replace('T', ' ')}" },
            c.sizeBytes.takeIf { it > 0 }?.let { "${(it + 524_288) / 1_048_576} MB" },
            when (c.georef) { "unverified" -> "borders left out"; else -> null },
        ).joinToString(" · ")
        if (facts.isNotEmpty()) Text(facts, color = Hud.TextFaint, fontSize = 11.sp, lineHeight = 15.sp)
        c.why?.let { Text(it, color = if (c.status == ImportCandidate.UNAVAILABLE) Hud.TextFaint else Hud.Caution, fontSize = 11.sp, lineHeight = 15.sp) }
        val partial = c.stages.filterValues { !it.startsWith("ok") && it != "shared" && !it.startsWith("shared") }
        if (partial.isNotEmpty()) Text(partial.entries.joinToString("; ") { "${it.key}: ${it.value}" }, color = Hud.TextDim, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (c.status != ImportCandidate.UNAVAILABLE) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            if (enabled) SetupKey(if (imported) "Import again" else "Import", if (imported) Icons.Default.Refresh else Icons.Default.Download, primary = !imported || c.status == ImportCandidate.CHANGED, onClick = onImport)
            if (imported && enabled) SetupKey("Remove", Icons.Default.Delete, onClick = onRemove)
            if (imported || hasLog) SetupKey("Save log…", Icons.Default.Save, onClick = onSaveLog)
            if (!enabled) CircularProgressIndicator(Modifier.size(14.dp), color = Hud.Amber, strokeWidth = 2.dp)
        }
    }
}
