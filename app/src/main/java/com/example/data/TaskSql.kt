package com.example.data

/**
 * SQL fragments shared by [TaskDao] queries.
 *
 * Priority is stored as the enum name (see [Converters]), so `ORDER BY priority DESC` sorted
 * the names alphabetically (URGENT, MEDIUM, LOW, HIGH) and put HIGH tasks below LOW ones.
 * [PRIORITY_RANK] maps each name to its [TaskPriority.level] so ordering follows importance.
 */
object TaskSql {
    const val PRIORITY_RANK =
        "(CASE priority WHEN 'URGENT' THEN 4 WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 WHEN 'LOW' THEN 1 ELSE 2 END)"
}
