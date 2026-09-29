package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.sql.DriverManager

/** Runs [TaskSql.PRIORITY_RANK] on a real SQLite engine, the same way Room's queries use it. */
class TaskSqlTest {

    private fun orderedPriorities(orderBy: String, stored: List<String>): List<String> =
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { it.executeUpdate("CREATE TABLE tasks (id INTEGER PRIMARY KEY, priority TEXT NOT NULL)") }
            conn.prepareStatement("INSERT INTO tasks (priority) VALUES (?)").use { insert ->
                stored.forEach { insert.setString(1, it); insert.executeUpdate() }
            }
            conn.createStatement().use { st ->
                st.executeQuery("SELECT priority FROM tasks ORDER BY $orderBy, id ASC").use { rs ->
                    buildList { while (rs.next()) add(rs.getString(1)) }
                }
            }
        }

    @Test
    fun ordersByImportanceNotByName() {
        val stored = listOf("LOW", "HIGH", "MEDIUM", "URGENT")
        assertEquals(
            listOf("URGENT", "HIGH", "MEDIUM", "LOW"),
            orderedPriorities("${TaskSql.PRIORITY_RANK} DESC", stored)
        )
        // The previous query: alphabetical, with HIGH last.
        assertEquals(listOf("URGENT", "MEDIUM", "LOW", "HIGH"), orderedPriorities("priority DESC", stored))
    }

    @Test
    fun rankMatchesEnumLevels() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            TaskPriority.entries.forEach { p ->
                val rank = conn.createStatement().use { st ->
                    st.executeQuery("SELECT ${TaskSql.PRIORITY_RANK} FROM (SELECT '${p.name}' AS priority)").use { rs ->
                        rs.next(); rs.getInt(1)
                    }
                }
                assertEquals(p.name, p.level, rank)
            }
        }
    }

    @Test
    fun unknownValuesRankLikeMediumAsTheConverterReadsThem() {
        val ordered = orderedPriorities("${TaskSql.PRIORITY_RANK} DESC", listOf("LOW", "bogus", "HIGH"))
        assertEquals(listOf("HIGH", "bogus", "LOW"), ordered)
        assertEquals(TaskPriority.MEDIUM, Converters().toPriority("bogus"))
    }
}
