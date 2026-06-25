package com.pulsepilot.app

import android.content.Context
import org.json.JSONArray

class PulseStore(context: Context) {
    private val prefs = context.getSharedPreferences("pulse_pilot", Context.MODE_PRIVATE)

    fun tasks(): List<TaskItem> = read("tasks") { o ->
        TaskItem(o.getString("id"), o.getString("title"), o.getInt("minutes"), o.getBoolean("done"), o.getString("date"))
    }

    fun foods(): List<FoodEntry> = read("foods") { o ->
        FoodEntry(o.getString("id"), o.getString("name"), o.getInt("calories"), o.getInt("protein"), o.getString("date"))
    }

    fun weights(): List<WeightEntry> = read("weights") { o ->
        WeightEntry(o.getString("id"), o.getDouble("kg"), o.getString("date"))
    }

    fun goals() = Goals(
        prefs.getInt("goal_calories", 2200), prefs.getInt("goal_protein", 120),
        prefs.getInt("goal_focus", 180), prefs.getFloat("goal_weight", 70f).toDouble()
    )

    fun saveTasks(items: List<TaskItem>) = save("tasks", items.map { it.toJson() })
    fun saveFoods(items: List<FoodEntry>) = save("foods", items.map { it.toJson() })
    fun saveWeights(items: List<WeightEntry>) = save("weights", items.map { it.toJson() })
    fun saveGoals(g: Goals) = prefs.edit().putInt("goal_calories", g.calories)
        .putInt("goal_protein", g.protein).putInt("goal_focus", g.focusMinutes)
        .putFloat("goal_weight", g.targetWeight.toFloat()).apply()

    private fun save(key: String, values: List<org.json.JSONObject>) {
        prefs.edit().putString(key, JSONArray(values).toString()).apply()
    }

    private fun <T> read(key: String, mapper: (org.json.JSONObject) -> T): List<T> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]"))
        (0 until array.length()).map { mapper(array.getJSONObject(it)) }
    }.getOrDefault(emptyList())
}
