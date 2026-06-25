package com.pulsepilot.app

import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val minutes: Int,
    val done: Boolean = false,
    val date: String = LocalDate.now().toString()
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("title", title); put("minutes", minutes); put("done", done); put("date", date)
    }
}

data class FoodEntry(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val calories: Int,
    val protein: Int,
    val date: String = LocalDate.now().toString()
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("calories", calories); put("protein", protein); put("date", date)
    }
}

data class WeightEntry(
    val id: String = UUID.randomUUID().toString(),
    val kg: Double,
    val date: String = LocalDate.now().toString()
) {
    fun toJson() = JSONObject().apply { put("id", id); put("kg", kg); put("date", date) }
}

data class Goals(
    val calories: Int = 2200,
    val protein: Int = 120,
    val focusMinutes: Int = 180,
    val targetWeight: Double = 70.0
)
