package com.pulsepilot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Ink = Color(0xFF18202F)
private val Indigo = Color(0xFF6558F5)
private val Mint = Color(0xFF23B899)
private val Peach = Color(0xFFFF8A65)
private val Page = Color(0xFFF7F8FC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PulsePilotApp(PulseStore(this)) }
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Default.Home), TASKS("Tasks", Icons.Default.CheckCircle),
    FOOD("Food", Icons.Default.Restaurant), PROGRESS("Progress", Icons.Default.ShowChart),
    COACH("AI Coach", Icons.Default.AutoAwesome)
}

@Composable
fun PulsePilotApp(store: PulseStore) {
    var tab by remember { mutableStateOf(Tab.TODAY) }
    var tasks by remember { mutableStateOf(store.tasks()) }
    var foods by remember { mutableStateOf(store.foods()) }
    var weights by remember { mutableStateOf(store.weights()) }
    var goals by remember { mutableStateOf(store.goals()) }
    var settings by remember { mutableStateOf(false) }

    fun setTasks(value: List<TaskItem>) { tasks = value; store.saveTasks(value) }
    fun setFoods(value: List<FoodEntry>) { foods = value; store.saveFoods(value) }
    fun setWeights(value: List<WeightEntry>) { weights = value; store.saveWeights(value) }

    MaterialTheme(
        colorScheme = lightColorScheme(primary = Indigo, secondary = Mint, background = Page, surface = Color.White),
        typography = Typography(bodyLarge = MaterialTheme.typography.bodyLarge.copy(color = Ink))
    ) {
        Scaffold(
            containerColor = Page,
            topBar = {
                TopAppBar(
                    title = { Column { Text("PulsePilot", fontWeight = FontWeight.ExtraBold); Text(LocalDate.now().toString(), fontSize = 12.sp, color = Color.Gray) } },
                    actions = { IconButton(onClick = { settings = true }) { Icon(Icons.Default.Settings, "Goals") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Page)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    Tab.entries.forEach { item ->
                        NavigationBarItem(selected = tab == item, onClick = { tab = item },
                            icon = { Icon(item.icon, item.label) }, label = { Text(item.label, fontSize = 10.sp) })
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (tab) {
                    Tab.TODAY -> TodayScreen(tasks, foods, weights, goals, { tab = it })
                    Tab.TASKS -> TasksScreen(tasks, ::setTasks)
                    Tab.FOOD -> FoodScreen(foods, goals, ::setFoods)
                    Tab.PROGRESS -> ProgressScreen(weights, tasks, goals, ::setWeights)
                    Tab.COACH -> CoachScreen(tasks, foods, weights, goals, CoachClient(BuildConfig.AI_BASE_URL))
                }
            }
        }
        if (settings) GoalsDialog(goals, onDismiss = { settings = false }) {
            goals = it; store.saveGoals(it); settings = false
        }
    }
}

@Composable
private fun TodayScreen(tasks: List<TaskItem>, foods: List<FoodEntry>, weights: List<WeightEntry>, goals: Goals, go: (Tab) -> Unit) {
    val today = LocalDate.now().toString()
    val dayTasks = tasks.filter { it.date == today }
    val dayFoods = foods.filter { it.date == today }
    val calories = dayFoods.sumOf { it.calories }
    val protein = dayFoods.sumOf { it.protein }
    val focus = dayTasks.filter { it.done }.sumOf { it.minutes }
    val score = productivityScore(dayTasks, focus, goals.focusMinutes)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Good day 👋", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Text("Small wins, clearly visible.", color = Color.Gray)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Ink), shape = RoundedCornerShape(24.dp)) {
                Row(Modifier.padding(22.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(progress = { score / 100f }, color = Mint, trackColor = Color.DarkGray, strokeWidth = 9.dp, modifier = Modifier.size(74.dp))
                    Spacer(Modifier.width(18.dp))
                    Column { Text("$score% productive", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("$focus focused minutes completed", color = Color.LightGray) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Protein", "$protein / ${goals.protein} g", protein.toFloat() / goals.protein, Mint, Modifier.weight(1f)) { go(Tab.FOOD) }
                MetricCard("Calories", "$calories / ${goals.calories}", calories.toFloat() / goals.calories, Peach, Modifier.weight(1f)) { go(Tab.FOOD) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Tasks", "${dayTasks.count { it.done }} / ${dayTasks.size}", if (dayTasks.isEmpty()) 0f else dayTasks.count { it.done }.toFloat() / dayTasks.size, Indigo, Modifier.weight(1f)) { go(Tab.TASKS) }
                MetricCard("Weight", weights.maxByOrNull { it.date }?.let { "${it.kg} kg" } ?: "Add entry", 0f, Color(0xFF4A90E2), Modifier.weight(1f)) { go(Tab.PROGRESS) }
            }
        }
        item { InsightCard(buildInsight(dayTasks, calories, protein, weights, goals)) { go(Tab.COACH) } }
    }
}

@Composable
private fun MetricCard(title: String, value: String, progress: Float, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, color = Color.Gray, fontSize = 13.sp); Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, color = color, trackColor = color.copy(alpha = .15f), modifier = Modifier.fillMaxWidth().height(7.dp))
        }
    }
}

@Composable
private fun TasksScreen(tasks: List<TaskItem>, update: (List<TaskItem>) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    val today = LocalDate.now().toString(); val day = tasks.filter { it.date == today }
    ScreenList("Today’s tasks", "Plan focused work and count what gets finished.", Icons.Default.Add, { showAdd = true }) {
        if (day.isEmpty()) item { EmptyState("No tasks yet", "Add one clear, finishable task.") }
        items(day, key = { it.id }) { task ->
            Card(shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(task.done, onCheckedChange = { checked -> update(tasks.map { if (it.id == task.id) it.copy(done = checked) else it }) })
                    Column(Modifier.weight(1f)) { Text(task.title, fontWeight = FontWeight.SemiBold); Text("${task.minutes} min focus", color = Color.Gray, fontSize = 13.sp) }
                    IconButton(onClick = { update(tasks.filterNot { it.id == task.id }) }) { Icon(Icons.Default.DeleteOutline, "Delete", tint = Color.Gray) }
                }
            }
        }
    }
    if (showAdd) AddTaskDialog({ showAdd = false }) { update(tasks + it); showAdd = false }
}

@Composable
private fun FoodScreen(foods: List<FoodEntry>, goals: Goals, update: (List<FoodEntry>) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    val today = LocalDate.now().toString(); val day = foods.filter { it.date == today }
    val cal = day.sumOf { it.calories }; val protein = day.sumOf { it.protein }
    ScreenList("Nutrition", "$protein g protein · $cal kcal today", Icons.Default.Add, { showAdd = true }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Protein", "$protein / ${goals.protein} g", protein.toFloat()/goals.protein, Mint, Modifier.weight(1f)) {}
                MetricCard("Calories", "$cal / ${goals.calories}", cal.toFloat()/goals.calories, Peach, Modifier.weight(1f)) {}
            }
        }
        if (day.isEmpty()) item { EmptyState("Nothing logged", "Add a meal or snack—rough estimates are okay.") }
        items(day, key = { it.id }) { food ->
            Card(shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Mint.copy(alpha=.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Restaurant, null, tint = Mint) }
                    Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(food.name, fontWeight = FontWeight.Bold); Text("${food.protein} g protein · ${food.calories} kcal", color = Color.Gray) }
                    IconButton(onClick = { update(foods.filterNot { it.id == food.id }) }) { Icon(Icons.Default.Close, "Remove", tint = Color.Gray) }
                }
            }
        }
    }
    if (showAdd) AddFoodDialog({ showAdd = false }) { update(foods + it); showAdd = false }
}

@Composable
private fun ProgressScreen(weights: List<WeightEntry>, tasks: List<TaskItem>, goals: Goals, update: (List<WeightEntry>) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    val sorted = weights.sortedBy { it.date }.takeLast(14)
    ScreenList("Progress", "Trends matter more than any single day.", Icons.Default.Add, { showAdd = true }) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(18.dp).fillMaxWidth()) {
                    Text("Weight trend", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Target ${goals.targetWeight} kg", color = Color.Gray)
                    Spacer(Modifier.height(16.dp)); WeightChart(sorted, Modifier.fillMaxWidth().height(150.dp))
                }
            }
        }
        item {
            val sevenDays = (0..6).map { LocalDate.now().minusDays(it.toLong()).toString() }
            val active = sevenDays.count { d -> tasks.any { it.date == d && it.done } }
            Card(shape = RoundedCornerShape(20.dp)) { Column(Modifier.padding(18.dp).fillMaxWidth()) { Text("Weekly consistency", fontWeight = FontWeight.Bold); Text("$active of 7 active days", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Indigo); LinearProgressIndicator(progress = { active/7f }, modifier = Modifier.fillMaxWidth()) } }
        }
        items(sorted.reversed(), key = { it.id }) { w -> ListItem(headlineContent = { Text("${w.kg} kg", fontWeight = FontWeight.Bold) }, supportingContent = { Text(w.date) }, trailingContent = { IconButton({ update(weights.filterNot { it.id == w.id }) }) { Icon(Icons.Default.DeleteOutline, "Delete") } }) }
    }
    if (showAdd) AddWeightDialog({ showAdd = false }) { update(weights + it); showAdd = false }
}

@Composable
private fun WeightChart(entries: List<WeightEntry>, modifier: Modifier) {
    if (entries.size < 2) { Box(modifier, contentAlignment = Alignment.Center) { Text("Add at least two entries to see a trend", color = Color.Gray) }; return }
    val min = entries.minOf { it.kg }; val max = entries.maxOf { it.kg }; val range = (max-min).coerceAtLeast(1.0)
    Canvas(modifier) {
        val points = entries.mapIndexed { index, entry -> Offset(index * size.width/(entries.size-1), size.height - ((entry.kg-min)/range*size.height).toFloat()) }
        points.zipWithNext().forEach { (a,b) -> drawLine(Indigo, a, b, 7f) }
        points.forEach { drawCircle(Mint, 8f, it) }
    }
}

@Composable
private fun CoachScreen(tasks: List<TaskItem>, foods: List<FoodEntry>, weights: List<WeightEntry>, goals: Goals, client: CoachClient) {
    val today = LocalDate.now().toString(); var question by remember { mutableStateOf("") }; var answer by remember { mutableStateOf("Ask me to review your day or suggest your next healthy action.") }; var loading by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    val context = buildInsight(tasks.filter { it.date == today }, foods.filter { it.date == today }.sumOf { it.calories }, foods.filter { it.date == today }.sumOf { it.protein }, weights, goals)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("AI Coach", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold); Text("Guidance grounded in the data you log.", color = Color.Gray) }
        item { InsightCard(context) {} }
        item { Card(shape = RoundedCornerShape(20.dp)) { Column(Modifier.padding(18.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AutoAwesome, null, tint = Indigo); Spacer(Modifier.width(8.dp)); Text("Coach", fontWeight = FontWeight.Bold) }; Spacer(Modifier.height(12.dp)); Text(answer) } } }
        item {
            OutlinedTextField(question, { question = it }, label = { Text("Ask about your day") }, modifier = Modifier.fillMaxWidth(), trailingIcon = {
                IconButton(onClick = { if (question.isNotBlank() && !loading) { val sent = question; question = ""; loading = true; scope.launch { answer = if (client.isConfigured()) runCatching { withContext(Dispatchers.IO) { client.ask(sent, context) } }.getOrElse { "The AI service is unavailable, so here’s the offline coach: ${localCoachAnswer(sent, context)}" } else localCoachAnswer(sent, context); loading = false } } }) { if (loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth=2.dp) else Icon(Icons.Default.Send, "Send", tint = Indigo) }
            }, shape = RoundedCornerShape(18.dp))
        }
        item { Text(if (client.isConfigured()) "AI backend connected. General wellness guidance only—not medical advice." else "Offline coaching is active. Add AI_BASE_URL to gradle.properties to connect the secure AI backend.", color = Color.Gray, fontSize = 12.sp) }
    }
}

private fun productivityScore(tasks: List<TaskItem>, focus: Int, goal: Int): Int {
    val completion = if (tasks.isEmpty()) 0f else tasks.count { it.done }.toFloat()/tasks.size
    return ((completion*.65f + (focus.toFloat()/goal).coerceAtMost(1f)*.35f)*100).roundToInt()
}

private fun buildInsight(tasks: List<TaskItem>, calories: Int, protein: Int, weights: List<WeightEntry>, goals: Goals): String = when {
    tasks.isEmpty() -> "Pick one important task and make it small enough to finish today. Momentum first."
    protein < goals.protein * .5 && calories > goals.calories * .6 -> "Protein is lagging behind calories. A lean protein choice next would balance your day."
    tasks.count { it.done } < tasks.size / 2 && tasks.size >= 3 -> "Your list may be too wide. Choose the single task that would make today feel successful."
    protein >= goals.protein && tasks.any { it.done } -> "You’re building a balanced day: useful work plus your protein target. Keep the next step simple."
    weights.size >= 2 -> "Your latest weight is ${weights.maxByOrNull { it.date }?.kg} kg. Watch the weekly trend—not daily noise."
    else -> "You have a workable plan. Complete one focus block, then log your next meal."
}

private fun localCoachAnswer(question: String, insight: String): String {
    val q = question.lowercase()
    return when {
        "protein" in q -> "Prioritize a protein-rich food you already enjoy, then use the Nutrition tab to see the remaining gap. $insight"
        "calorie" in q || "weight" in q -> "Aim for consistency rather than a perfect day. Review your calorie trend alongside weekly weight changes. $insight"
        "task" in q || "productive" in q || "focus" in q -> "Choose one task, define a 25–45 minute block, and remove everything else from view until it is done. $insight"
        else -> insight
    }
}

@Composable
private fun InsightCard(text: String, onClick: () -> Unit) { Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = Indigo.copy(alpha=.09f)), shape = RoundedCornerShape(20.dp)) { Row(Modifier.padding(18.dp), verticalAlignment = Alignment.Top) { Icon(Icons.Default.AutoAwesome, null, tint = Indigo); Spacer(Modifier.width(12.dp)); Column { Text("Smart insight", fontWeight = FontWeight.Bold, color = Indigo); Text(text) } } } }

@Composable
private fun ScreenList(title: String, subtitle: String, icon: ImageVector, action: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold); Text(subtitle, color = Color.Gray) }; FilledIconButton(action) { Icon(icon, "Add") } } }
        content()
    }
}

@Composable private fun EmptyState(title: String, text: String) { Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) { Column(Modifier.padding(28.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Inbox, null, tint = Color.LightGray, modifier = Modifier.size(48.dp)); Text(title, fontWeight = FontWeight.Bold); Text(text, color = Color.Gray) } } }

@Composable
private fun AddTaskDialog(close: () -> Unit, add: (TaskItem) -> Unit) { var name by remember { mutableStateOf("") }; var mins by remember { mutableStateOf("30") }; InputDialog("Add task", close, { if (name.isNotBlank()) add(TaskItem(title=name, minutes=mins.toIntOrNull() ?: 30)) }) { TextInput("Task", name) { name=it }; TextInput("Focus minutes", mins, true) { mins=it } } }

@Composable
private fun AddFoodDialog(close: () -> Unit, add: (FoodEntry) -> Unit) { var name by remember { mutableStateOf("") }; var cal by remember { mutableStateOf("") }; var protein by remember { mutableStateOf("") }; InputDialog("Log food", close, { if (name.isNotBlank()) add(FoodEntry(name=name, calories=cal.toIntOrNull() ?: 0, protein=protein.toIntOrNull() ?: 0)) }) { TextInput("Food or meal", name) { name=it }; TextInput("Calories", cal, true) { cal=it }; TextInput("Protein (g)", protein, true) { protein=it } } }

@Composable
private fun AddWeightDialog(close: () -> Unit, add: (WeightEntry) -> Unit) { var kg by remember { mutableStateOf("") }; InputDialog("Log weight", close, { kg.toDoubleOrNull()?.let { add(WeightEntry(kg=it)) } }) { TextInput("Weight (kg)", kg, true) { kg=it } } }

@Composable
private fun GoalsDialog(goals: Goals, onDismiss: () -> Unit, save: (Goals) -> Unit) { var cal by remember { mutableStateOf(goals.calories.toString()) }; var protein by remember { mutableStateOf(goals.protein.toString()) }; var focus by remember { mutableStateOf(goals.focusMinutes.toString()) }; var weight by remember { mutableStateOf(goals.targetWeight.toString()) }; InputDialog("Daily goals", onDismiss, { save(Goals(cal.toIntOrNull() ?: goals.calories, protein.toIntOrNull() ?: goals.protein, focus.toIntOrNull() ?: goals.focusMinutes, weight.toDoubleOrNull() ?: goals.targetWeight)) }) { TextInput("Calories",cal,true){cal=it}; TextInput("Protein (g)",protein,true){protein=it}; TextInput("Focus minutes",focus,true){focus=it}; TextInput("Target weight (kg)",weight,true){weight=it} } }

@Composable
private fun InputDialog(title: String, close: () -> Unit, save: () -> Unit, fields: @Composable ColumnScope.() -> Unit) { AlertDialog(onDismissRequest=close, title={Text(title)}, text={ Column(verticalArrangement=Arrangement.spacedBy(10.dp), content=fields) }, confirmButton={Button(onClick=save){Text("Save")}}, dismissButton={TextButton(onClick=close){Text("Cancel")}}) }

@Composable
private fun TextInput(label: String, value: String, number: Boolean=false, change: (String)->Unit) { OutlinedTextField(value, change, label={Text(label)}, singleLine=true, keyboardOptions=KeyboardOptions(keyboardType=if(number) KeyboardType.Decimal else KeyboardType.Text), modifier=Modifier.fillMaxWidth()) }
