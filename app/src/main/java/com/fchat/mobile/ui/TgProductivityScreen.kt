package com.fchat.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.R
import com.fchat.mobile.data.BusinessLabel
import com.fchat.mobile.data.BusinessProfile
import com.fchat.mobile.data.EventItem
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.NoteItem
import com.fchat.mobile.data.TaskList
import com.fchat.mobile.data.addListItem
import com.fchat.mobile.data.createBusinessLabel
import com.fchat.mobile.data.createEvent
import com.fchat.mobile.data.createList
import com.fchat.mobile.data.createNote
import com.fchat.mobile.data.deleteList
import com.fchat.mobile.data.deleteNote
import com.fchat.mobile.data.fetchBusiness
import com.fchat.mobile.data.fetchBusinessLabels
import com.fchat.mobile.data.fetchEvents
import com.fchat.mobile.data.fetchLists
import com.fchat.mobile.data.fetchNotes
import com.fchat.mobile.data.rsvpEvent
import com.fchat.mobile.data.toggleListItem
import kotlinx.coroutines.launch

@Composable
fun TgProductivityScreen(
    token: String,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf("notes") }
    var notes by remember { mutableStateOf<List<NoteItem>>(emptyList()) }
    var lists by remember { mutableStateOf<List<TaskList>>(emptyList()) }
    var events by remember { mutableStateOf<List<EventItem>>(emptyList()) }
    var business by remember { mutableStateOf<BusinessProfile?>(null) }
    var labels by remember { mutableStateOf<List<BusinessLabel>>(emptyList()) }
    var showCreate by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    suspend fun reload() {
        when (tab) {
            "notes" -> runCatching { notes = FcApi.fetchNotes(token) }
            "lists" -> runCatching { lists = FcApi.fetchLists(token) }
            "events" -> runCatching { events = FcApi.fetchEvents(token) }
            "business" -> {
                runCatching { business = FcApi.fetchBusiness(token) }
                runCatching { labels = FcApi.fetchBusinessLabels(token) }
            }
        }
    }

    LaunchedEffect(tab) { reload() }

    Box(modifier = Modifier.fillMaxSize().background(tg.bgGrouped)) {
        Column(modifier = Modifier.fillMaxSize()) {
            TgTopBar(title = "Productivity & Business", onNavClick = onBack)
            Row(modifier = Modifier.fillMaxWidth().background(tg.headerBg).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("notes" to "Notes", "lists" to "Tasks", "events" to "Events", "business" to "Business").forEach { (id, label) ->
                    val sel = tab == id
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { tab = id }.padding(horizontal = 8.dp)) {
                        Spacer(Modifier.height(10.dp))
                        Text(label, color = if (sel) Color.White else Color(0xCCDAE8F5), fontSize = 13.5.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, fontFamily = font)
                        Spacer(Modifier.height(9.dp))
                        Box(modifier = Modifier.width(if (sel) 32.dp else 0.dp).height(3.dp).background(if (sel) tg.tabIndicator else Color.Transparent))
                    }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (tab) {
                    "notes" -> {
                        if (notes.isEmpty()) item { Text("No notes yet. Tap + to create one.", color = tg.textSecondary, modifier = Modifier.padding(24.dp), fontFamily = font) }
                        items(notes, key = { it.id }) { n ->
                            Column(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(16.dp)) {
                                Row {
                                    Text(n.title.ifBlank { "Untitled Note" }, color = tg.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, modifier = Modifier.weight(1f))
                                    Text("Delete", color = tg.danger, fontSize = 12.5.sp, modifier = Modifier.clickable {
                                        scope.launch { runCatching { FcApi.deleteNote(token, n.id) }.onSuccess { reload() } }
                                    })
                                }
                                if (n.body.isNotBlank()) Text(n.body, color = tg.textSecondary, fontSize = 14.sp, fontFamily = font, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    "lists" -> {
                        if (lists.isEmpty()) item { Text("No task lists yet. Tap + to create one.", color = tg.textSecondary, modifier = Modifier.padding(24.dp), fontFamily = font) }
                        items(lists, key = { it.id }) { list ->
                            var newItem by remember { mutableStateOf("") }
                            Column(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row {
                                    Text(list.title, color = tg.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = font, modifier = Modifier.weight(1f))
                                    Text("Delete", color = tg.danger, fontSize = 12.5.sp, modifier = Modifier.clickable {
                                        scope.launch { runCatching { FcApi.deleteList(token, list.id) }.onSuccess { reload() } }
                                    })
                                }
                                list.items.forEach { itx ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().clickable {
                                        scope.launch { runCatching { FcApi.toggleListItem(token, list.id, itx.id, !itx.done) }.onSuccess { reload() } }
                                    }.padding(vertical = 4.dp)) {
                                        Box(modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)).background(if (itx.done) tg.accent else tg.chipBg), contentAlignment = Alignment.Center) {
                                            if (itx.done) Image(painter = painterResource(R.drawable.ic_check), contentDescription = null, colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(13.dp))
                                        }
                                        Text(itx.text, color = if (itx.done) tg.textHint else tg.text, textDecoration = if (itx.done) TextDecoration.LineThrough else TextDecoration.None, fontSize = 14.sp, fontFamily = font)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.weight(1f)) { TgOutlinedField(newItem, { newItem = it }, "Add item", "Buy milk") }
                                    Text("Add", color = tg.accent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                        if (newItem.isNotBlank()) {
                                            val txt = newItem.trim()
                                            newItem = ""
                                            scope.launch { runCatching { FcApi.addListItem(token, list.id, txt) }.onSuccess { reload() } }
                                        }
                                    }.padding(8.dp))
                                }
                            }
                        }
                    }
                    "events" -> {
                        if (events.isEmpty()) item { Text("No events scheduled. Tap + to create one.", color = tg.textSecondary, modifier = Modifier.padding(24.dp), fontFamily = font) }
                        items(events, key = { it.id }) { ev ->
                            Column(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(ev.title, color = tg.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                ev.location?.let { Text("Location: $it", color = tg.textSecondary, fontSize = 13.sp, fontFamily = font) }
                                Text("${formatTgDatePill(ev.startsAt)} at ${formatTgClock(ev.startsAt)}", color = tg.accent, fontSize = 13.sp, fontFamily = font)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("going" to "Going (${ev.going})", "maybe" to "Maybe (${ev.maybe})", "not_going" to "No (${ev.notGoing})").forEach { (st, lbl) ->
                                        val sel = ev.myStatus == st
                                        Text(
                                            text = lbl,
                                            color = if (sel) Color.White else tg.text,
                                            fontSize = 12.5.sp,
                                            fontFamily = font,
                                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (sel) tg.accent else tg.chipBg).clickable {
                                                scope.launch { runCatching { FcApi.rsvpEvent(token, ev.id, st) }.onSuccess { reload() } }
                                            }.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    "business" -> {
                        item {
                            SectionHeader("Business Profile")
                            Column(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(business?.name ?: "Not configured", color = tg.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
                                business?.location?.let { Text("Location: $it", color = tg.textSecondary, fontSize = 13.5.sp, fontFamily = font) }
                                business?.greeting?.let { Text("Greeting: $it", color = tg.textSecondary, fontSize = 13.5.sp, fontFamily = font) }
                                business?.away?.let { Text("Away reply: $it", color = tg.textSecondary, fontSize = 13.5.sp, fontFamily = font) }
                            }
                        }
                        item { SectionHeader("Chat Labels") }
                        if (labels.isEmpty()) item { Text("No business labels yet. Tap + to create one.", color = tg.textSecondary, modifier = Modifier.padding(16.dp), fontFamily = font) }
                        items(labels, key = { it.id }) { lbl ->
                            Row(modifier = Modifier.fillMaxWidth().background(tg.surface).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(tg.accent))
                                Text(lbl.name, color = tg.text, fontSize = 15.sp, fontFamily = font)
                            }
                            HorizontalDivider(color = tg.divider, thickness = 0.6.dp)
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }

        FloatingActionButton(
            onClick = { showCreate = true },
            containerColor = tg.fabBg,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(18.dp).size(54.dp),
        ) {
            Image(painter = painterResource(R.drawable.ic_plus), contentDescription = "Create", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(24.dp))
        }
    }

    if (showCreate) {
        var f1 by remember { mutableStateOf("") }
        var f2 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = tg.surface,
            title = { Text("New ${tab.replaceFirstChar { it.uppercase() }}", color = tg.text, fontFamily = font) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TgOutlinedField(f1, { f1 = it }, if (tab == "business") "Label name" else "Title")
                    if (tab == "notes" || tab == "events") {
                        TgOutlinedField(f2, { f2 = it }, if (tab == "notes") "Content" else "Location", singleLine = tab == "events")
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = f1.isNotBlank(), onClick = {
                    showCreate = false
                    scope.launch {
                        runCatching {
                            when (tab) {
                                "notes" -> FcApi.createNote(token, f1.trim(), f2.trim())
                                "lists" -> FcApi.createList(token, f1.trim())
                                "events" -> {
                                    val start = System.currentTimeMillis() + 3600_000L
                                    FcApi.createEvent(token, f1.trim(), f2.trim(), start, start + 3600_000L)
                                }
                                "business" -> FcApi.createBusinessLabel(token, f1.trim())
                            }
                            reload()
                            onToast("Created")
                        }.onFailure { onToast(it.message ?: "Failed") }
                    }
                }) { Text("Save", color = tg.accent, fontWeight = FontWeight.Bold, fontFamily = font) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel", color = tg.textSecondary, fontFamily = font) } },
        )
    }
}
