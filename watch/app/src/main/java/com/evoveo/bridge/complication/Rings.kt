package com.evoveo.bridge.complication

/** Activity-ring goals and progress (pure). */
object Rings {

    const val STEPS_GOAL = 10_000.0
    const val CALORIES_GOAL = 600.0
    const val DISTANCE_GOAL_M = 5_000.0

    /** Outer→inner ring fractions in [0,1]: steps, calories, distance. */
    fun fractions(steps: Double, calories: Double, distanceM: Double): Triple<Float, Float, Float> =
        Triple(
            (steps / STEPS_GOAL).toFloat().coerceIn(0f, 1f),
            (calories / CALORIES_GOAL).toFloat().coerceIn(0f, 1f),
            (distanceM / DISTANCE_GOAL_M).toFloat().coerceIn(0f, 1f),
        )
}
