package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableStateOf
import com.example.ui.components.LocalRightSidebarController
import com.example.ui.components.RightSidebarItem
import com.example.ui.components.RightSidebarSpec
import com.example.ui.components.SanctuaryDashedDivider
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.theme.LocalSanctuaryColors
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

private data class SavedReadingPlan(
    val id: String,
    val name: String,
    val startDay: Int,
    val disabledSessions: Set<Int>
)

private fun loadSavedPlans(prefs: android.content.SharedPreferences): List<SavedReadingPlan> {
    val raw = prefs.getString("saved_plans_json", null) ?: return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id").ifBlank { return@mapNotNull null }
            val name = obj.optString("name").ifBlank { "Plan" }
            val startDay = obj.optInt("startDay", 1).coerceAtLeast(1)
            val disArr = obj.optJSONArray("disabled") ?: JSONArray()
            val disabled = (0 until disArr.length()).mapNotNull { j -> disArr.optInt(j, -1).takeIf { it >= 0 } }.toSet()
            SavedReadingPlan(id, name, startDay, disabled)
        }
    }.getOrDefault(emptyList())
}

private fun saveSavedPlans(prefs: android.content.SharedPreferences, list: List<SavedReadingPlan>) {
    val arr = JSONArray()
    list.forEach { p ->
        val obj = JSONObject()
        obj.put("id", p.id)
        obj.put("name", p.name)
        obj.put("startDay", p.startDay)
        val disArr = JSONArray()
        p.disabledSessions.forEach { disArr.put(it) }
        obj.put("disabled", disArr)
        arr.put(obj)
    }
    prefs.edit().putString("saved_plans_json", arr.toString()).apply()
}

/** Ein einzelner Tages-Leseabschnitt des Leseplans. */
data class PlanReading(
    val sessionIndex: Int,
    val label: String,
    val book: String,
    val chapter: Int
)

/** Aufgebauter Leseplan: pro Session eine geordnete Liste von Leseabschnitten. */
data class ReadingPlan(
    val name: String,
    val sessions: List<List<PlanReading>>
)

private const val PLAN_FILE_NAME = "horner_leseplan.json"
private const val PLAN_ASSET_NAME = "horner_leseplan.json"

/**
 * Lädt den Leseplan: bevorzugt eine eigene JSON aus filesDir, sonst der Standard-Horner-Plan
 * aus den Assets. Schema: { "name": "...", "books": {"1.Mo": 50, ...}, "sessions": [["1.Mo", ...], ...] }
 */
fun loadReadingPlan(context: Context): ReadingPlan? {
    val raw = runCatching {
        val custom = File(context.filesDir, PLAN_FILE_NAME)
        if (custom.exists()) custom.readText() else context.assets.open(PLAN_ASSET_NAME).bufferedReader().use { it.readText() }
    }.getOrNull() ?: return null
    return runCatching { parseReadingPlan(raw) }.getOrNull()
}

private fun parseReadingPlan(raw: String): ReadingPlan {
    val root = JSONObject(raw)
    val name = root.optString("name", "Leseplan").ifBlank { "Leseplan" }
    val booksObj = root.optJSONObject("books") ?: JSONObject()
    val chapterCounts = HashMap<String, Int>()
    val bookKeys = booksObj.keys()
    while (bookKeys.hasNext()) {
        val k = bookKeys.next()
        chapterCounts[k] = booksObj.optInt(k, 0)
    }
    val sessionsArr = root.optJSONArray("sessions") ?: return ReadingPlan(name, emptyList())
    val sessions = ArrayList<List<PlanReading>>(sessionsArr.length())
    for (s in 0 until sessionsArr.length()) {
        val arr = sessionsArr.optJSONArray(s) ?: continue
        val refs = ArrayList<PlanReading>()
        for (i in 0 until arr.length()) {
            val token = arr.optString(i, "").trim()
            if (token.isEmpty()) continue
            when (token) {
                "Psalmen_ohne_119" -> {
                    for (c in 1..150) if (c != 119) refs.add(PlanReading(s, "Ps $c", "Psalmen", c))
                }
                "Psalm_119" -> {
                    for (part in 1..22) {
                        val start = (part - 1) * 8 + 1
                        val end = part * 8
                        refs.add(PlanReading(s, "Ps 119,$start-$end", "Psalmen", 119))
                    }
                }
                else -> {
                    val count = chapterCounts[token] ?: 0
                    for (c in 1..count) refs.add(PlanReading(s, "$token $c", token, c))
                }
            }
        }
        sessions.add(refs)
    }
    return ReadingPlan(name, sessions)
}

/**
 * Tagesleseplan (Standard: Horner Leseplan). 19 Sessions laufen parallel;
 * an Tag N liest jede Session ihren Abschnitt (N-1) mod Länge.
 */
@Composable
fun ReadingPlanScreen(
    onBack: () -> Unit,
    onOpenChapter: (book: String, chapter: Int) -> Unit,
    onImportPlan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val context = LocalContext.current
    val plan = remember(context) { loadReadingPlan(context) }
    val prefs = remember(context) { context.getSharedPreferences("reading_plan_prefs", Context.MODE_PRIVATE) }
    var day by rememberSaveable { mutableIntStateOf(prefs.getInt("last_day", LocalDate.now().dayOfYear).coerceAtLeast(1)) }
    var completedKey by remember(day) {
        mutableStateOf(prefs.getStringSet("done_day_$day", emptySet())?.toSet().orEmpty())
    }
    var disabledSessions by remember {
        mutableStateOf(prefs.getStringSet("disabled_sessions", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet().orEmpty())
    }
    var savedPlans by remember { mutableStateOf(loadSavedPlans(prefs)) }
    var activePlanId by remember { mutableStateOf(prefs.getString("active_plan_id", "default") ?: "default") }
    var showPlanDialog by remember { mutableStateOf(false) }
    var showCreatePlanDialog by remember { mutableStateOf(false) }

    val activeCustomPlan = savedPlans.firstOrNull { it.id == activePlanId }
    val activePlanTitle = activeCustomPlan?.name ?: (plan?.name ?: "Leseplan")

    fun activatePlan(id: String) {
        activePlanId = id
        prefs.edit().putString("active_plan_id", id).apply()
        val chosen = savedPlans.firstOrNull { it.id == id }
        if (chosen != null) {
            disabledSessions = chosen.disabledSessions
            day = chosen.startDay
            prefs.edit()
                .putStringSet("disabled_sessions", chosen.disabledSessions.map { it.toString() }.toSet())
                .putInt("last_day", chosen.startDay)
                .apply()
        } else {
            disabledSessions = emptySet()
            prefs.edit().putStringSet("disabled_sessions", emptySet()).apply()
        }
    }

    // Rechte Kontext-Sidebar (RightSidebarSpec wie BibleReader)
    val rpSidebarController = LocalRightSidebarController.current
    val rpSidebarSpec = RightSidebarSpec(
        title = activePlanTitle,
        subtitle = "Tag $day",
        sections = buildList {
            add(
                "PLÄNE" to buildList {
                    val totalSessions = plan?.sessions?.size ?: 0
                    add(
                        RightSidebarItem(
                            id = "rp_plan_default",
                            label = plan?.name ?: "Horner Leseplan",
                            icon = Icons.Outlined.CheckCircle,
                            badgeText = if (totalSessions > 0) totalSessions.toString() else null,
                            dotColor = if (activePlanId == "default") palette.accent else null,
                            onClick = { activatePlan("default") }
                        )
                    )
                    savedPlans.forEach { sp ->
                        val activeCount = (totalSessions - sp.disabledSessions.size).coerceAtLeast(0)
                        add(
                            RightSidebarItem(
                                id = "rp_plan_${sp.id}",
                                label = sp.name,
                                icon = Icons.Outlined.CheckCircle,
                                badgeText = activeCount.toString(),
                                dotColor = if (activePlanId == sp.id) palette.accent else null,
                                onClick = { activatePlan(sp.id) }
                            )
                        )
                    }
                }
            )
            add(
                "VERWALTUNG" to buildList {
                    add(
                        RightSidebarItem(
                            id = "rp_new_plan",
                            label = "Neuen Plan erstellen",
                            icon = Icons.Outlined.Add,
                            onClick = { showCreatePlanDialog = true }
                        )
                    )
                    add(
                        RightSidebarItem(
                            id = "rp_customize",
                            label = "Start-Tag & Sessions",
                            icon = Icons.Outlined.Tune,
                            onClick = { showPlanDialog = true }
                        )
                    )
                    if (activeCustomPlan != null) {
                        add(
                            RightSidebarItem(
                                id = "rp_delete_plan",
                                label = "Plan löschen",
                                icon = Icons.Outlined.Refresh,
                                dotColor = palette.danger,
                                onClick = {
                                    val updated = savedPlans.filterNot { it.id == activeCustomPlan.id }
                                    savedPlans = updated
                                    saveSavedPlans(prefs, updated)
                                    activatePlan("default")
                                }
                            )
                        )
                    }
                    add(
                        RightSidebarItem(
                            id = "rp_import_json",
                            label = "JSON importieren",
                            icon = Icons.Outlined.Add,
                            onClick = onImportPlan
                        )
                    )
                    add(
                        RightSidebarItem(
                            id = "rp_reset_today",
                            label = "Fortschritt heute zurücksetzen",
                            icon = Icons.Outlined.Refresh,
                            onClick = {
                                completedKey = emptySet()
                                prefs.edit().remove("done_day_$day").apply()
                            }
                        )
                    )
                }
            )
        }
    )
    androidx.compose.runtime.LaunchedEffect(rpSidebarController, rpSidebarSpec) {
        rpSidebarController?.publish(rpSidebarSpec)
    }
    androidx.compose.runtime.DisposableEffect(rpSidebarController) {
        onDispose {
            if (rpSidebarController?.spec?.title == activePlanTitle) {
                rpSidebarController.publish(null)
            }
        }
    }

    val allReadings = remember(plan, day) {
        plan?.sessions?.mapIndexedNotNull { idx, refs ->
            if (refs.isEmpty()) null else refs[((day - 1).coerceAtLeast(0)) % refs.size]
        }.orEmpty()
    }
    val readings = remember(allReadings, disabledSessions) {
        allReadings.filter { it.sessionIndex !in disabledSessions }
    }
    val doneCount = remember(readings, completedKey) {
        readings.count { "${it.sessionIndex}" in completedKey }
    }
    val progress = if (readings.isEmpty()) 0f else (doneCount.toFloat() / readings.size.toFloat()).coerceIn(0f, 1f)
    val nextReading = remember(readings, completedKey) {
        readings.firstOrNull { "${it.sessionIndex}" !in completedKey }
    }

    fun toggleCompleted(sessionIndex: Int) {
        val key = sessionIndex.toString()
        val updated = if (key in completedKey) completedKey - key else completedKey + key
        completedKey = updated
        prefs.edit().putStringSet("done_day_$day", updated).putInt("last_day", day).apply()
    }

    fun setDay(newDay: Int) {
        val safe = newDay.coerceAtLeast(1)
        day = safe
        prefs.edit().putInt("last_day", safe).apply()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("reading_plan_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 10.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("reading_plan_back")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Zurück", tint = palette.text)
            }
            Column(modifier = Modifier.weight(1f)) {
                SanctuaryPageHeader(
                    title = activePlanTitle,
                    subtitle = "Tag $day · $doneCount / ${readings.size} erledigt"
                )
            }
        }

        // Progressbar + Tagessteuerung
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = palette.accent,
                trackColor = palette.border
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${(progress * 100).toInt()} % heute",
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted, fontWeight = FontWeight.Medium)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { setDay(day - 1) }) {
                        Icon(Icons.Outlined.ChevronLeft, contentDescription = "Vorheriger Tag", tint = palette.text)
                    }
                    Text(
                        text = "Tag $day",
                        style = MaterialTheme.typography.titleSmall.copy(color = palette.text, fontWeight = FontWeight.SemiBold)
                    )
                    IconButton(onClick = { setDay(day + 1) }) {
                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Nächster Tag", tint = palette.text)
                    }
                }
            }
        }

        HorizontalDivider(color = palette.border, thickness = 1.dp)

        if (plan == null || readings.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "Keine aktiven Abschnitte.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.muted)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(readings, key = { idx, r -> "plan_${r.sessionIndex}_$idx" }) { idx, reading ->
                    val isDone = reading.sessionIndex.toString() in completedKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.zebraRowBackground(idx))
                            .clickable { onOpenChapter(reading.book, reading.chapter) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { toggleCompleted(reading.sessionIndex) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (isDone) "Erledigt" else "Als erledigt markieren",
                                tint = if (isDone) palette.accent else palette.muted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = palette.muted,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = reading.label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (isDone) palette.muted else palette.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = palette.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    SanctuaryDashedDivider(color = palette.border)
                }
            }
        }

        // Nächste auf der Liste: Direkt-Sprung
        if (nextReading != null) {
            HorizontalDivider(color = palette.border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .clickable { onOpenChapter(nextReading.book, nextReading.chapter) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("reading_plan_next_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Nächste auf der Liste: ${nextReading.label}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = palette.accent)
            }
        }
    }

    if (showPlanDialog && plan != null) {
        var dayDraft by remember(day) { mutableStateOf(day.toString()) }
        var disabledDraft by remember(disabledSessions) { mutableStateOf(disabledSessions) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showPlanDialog = false },
            title = { Text("Leseplan anpassen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = dayDraft,
                        onValueChange = { v -> dayDraft = v.filter { it.isDigit() } },
                        label = { Text("Start-Tag") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Aktive Sessions (${plan.sessions.size - disabledDraft.size}/${plan.sessions.size})",
                        style = MaterialTheme.typography.labelMedium.copy(color = palette.muted)
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        itemsIndexed(plan.sessions) { sIdx, refs ->
                            val label = refs.firstOrNull()?.label ?: "Session ${sIdx + 1}"
                            val enabled = sIdx !in disabledDraft
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        disabledDraft = if (enabled) disabledDraft + sIdx else disabledDraft - sIdx
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.Checkbox(
                                    checked = enabled,
                                    onCheckedChange = {
                                        disabledDraft = if (it) disabledDraft - sIdx else disabledDraft + sIdx
                                    }
                                )
                                Text(
                                    text = "${sIdx + 1}. $label",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        disabledSessions = disabledDraft
                        prefs.edit()
                            .putStringSet("disabled_sessions", disabledDraft.map { it.toString() }.toSet())
                            .apply()
                        dayDraft.toIntOrNull()?.let { setDay(it) }
                        showPlanDialog = false
                    }
                ) { Text("Speichern") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showPlanDialog = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showCreatePlanDialog && plan != null) {
        var nameDraft by remember { mutableStateOf("") }
        var dayDraft by remember { mutableStateOf("1") }
        var disabledDraft by remember { mutableStateOf(emptySet<Int>()) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showCreatePlanDialog = false },
            title = { Text("Neuen Leseplan erstellen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Plan-Name") },
                        placeholder = { Text("z. B. Mein NT-Plan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = dayDraft,
                        onValueChange = { v -> dayDraft = v.filter { it.isDigit() } },
                        label = { Text("Start-Tag") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Sessions auswählen (${plan.sessions.size - disabledDraft.size}/${plan.sessions.size})",
                        style = MaterialTheme.typography.labelMedium.copy(color = palette.muted)
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                        itemsIndexed(plan.sessions) { sIdx, refs ->
                            val label = refs.firstOrNull()?.label ?: "Session ${sIdx + 1}"
                            val enabled = sIdx !in disabledDraft
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        disabledDraft = if (enabled) disabledDraft + sIdx else disabledDraft - sIdx
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.Checkbox(
                                    checked = enabled,
                                    onCheckedChange = {
                                        disabledDraft = if (it) disabledDraft - sIdx else disabledDraft + sIdx
                                    }
                                )
                                Text(
                                    text = "${sIdx + 1}. $label",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val safeName = nameDraft.trim().ifBlank { "Plan ${savedPlans.size + 1}" }
                        val startD = dayDraft.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val newPlan = SavedReadingPlan(
                            id = "p_${System.currentTimeMillis()}",
                            name = safeName,
                            startDay = startD,
                            disabledSessions = disabledDraft
                        )
                        val updated = savedPlans + newPlan
                        savedPlans = updated
                        saveSavedPlans(prefs, updated)
                        activatePlan(newPlan.id)
                        showCreatePlanDialog = false
                    }
                ) { Text("Erstellen") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showCreatePlanDialog = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}
