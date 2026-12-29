package com.upkeep.app.core.model

/** Row counts for the health score: every active task, and how many are already late. */
data class TaskCounts(
    val total: Int,
    val overdue: Int,
)
