package com.divyateja.jimvro.ui

import com.divyateja.jimvro.ui.theme.AccentColor

data class AppSettings(
    val weightUnit: String = "kg",
    val lengthUnit: String = "cm",
    val calorieTarget: Int = 2_000,
    val proteinTarget: Int = 150,
    val nutritionGoalsConfirmed: Boolean = false,
    val nutritionGoal: String = "",
    val nutritionPlanWeightKg: Double? = null,
    val restSeconds: Int = 90,
    val proteinRemindersEnabled: Boolean = true,
    val bodyRemindersEnabled: Boolean = true,
    val breakfastReminderMinutes: Int = 8 * 60,
    val lunchReminderMinutes: Int = 13 * 60,
    val dinnerReminderMinutes: Int = 20 * 60,
    val missionStartDate: String = "",
    val missionEndDate: String = "",
    val goalWeightKg: Double? = null,
    val weeklyTrainingTarget: Int = 4,
    val healthConnectAutoSync: Boolean = false,
    val geminiApiKey: String = "",
    val accentColor: AccentColor = AccentColor.Default,
    val touchFeedbackEnabled: Boolean = true,
)

internal fun Double.displayWeight(settings: AppSettings): Double =
    if (settings.weightUnit == "lb") this * 2.2046226218 else this

internal fun Double.storageWeight(settings: AppSettings): Double =
    if (settings.weightUnit == "lb") this / 2.2046226218 else this

internal fun Double.displayLength(settings: AppSettings): Double =
    if (settings.lengthUnit == "in") this / 2.54 else this

internal fun Double.storageLength(settings: AppSettings): Double =
    if (settings.lengthUnit == "in") this * 2.54 else this
