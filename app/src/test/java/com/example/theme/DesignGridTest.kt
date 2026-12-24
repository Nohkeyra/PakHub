package com.example.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** Keeps the measures of the app on one grid and its type on one scale. The 3D scene has measures of its own. */
class DesignGridTest {
    private val sources = File("src/main/java/com/example").walk()
        .filter { it.extension == "kt" && "boxpreview" !in it.path }
        .flatMap { file -> file.readLines().mapIndexed { index, line -> "${file.name}:${index + 1}" to line } }
        .toList()

    @Test
    fun `every distance is a multiple of four`() {
        val distance = Regex("""(?<![\d.\w])(\d+(?:\.\d+)?)\.dp\b""")
        val drawn = Regex("""border\(|BorderStroke|strokeWidth|\.toPx\(\)""")
        val off = sources.filterNot { (_, line) -> drawn.containsMatchIn(line) }.flatMap { (place, line) ->
            distance.findAll(line).map { it.groupValues[1].toFloat() }.filter { it % 4 != 0f && it != 1f }.map { "$place $it" }.toList()
        }
        assertEquals(emptyList<String>(), off)
    }

    @Test
    fun `text takes its size from the scale`() {
        val own = sources.filter { (place, line) -> !place.startsWith("Type.kt") && Regex("""fontSize = \d|lineHeight = \d""").containsMatchIn(line) }
        assertEquals(emptyList<String>(), own.map { it.first }.filterNot { it.startsWith("OrderWidget") || it.startsWith("Widget") })
    }
}
