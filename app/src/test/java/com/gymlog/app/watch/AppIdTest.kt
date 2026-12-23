package com.gymlog.app.watch

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppIdTest {
    @Test
    fun `app and watchapp agree on the application id`() {
        val gradle = File("build.gradle.kts").readText()
        val pebble = File("../pebble/package.json").readText()
        data class Case(val name: String, val ok: Boolean)
        val cases = listOf(
            Case("applicationId is io.github.endruch.bodylog", gradle.contains("applicationId = \"io.github.endruch.bodylog\"")),
            Case("namespace stays com.gymlog.app", gradle.contains("namespace = \"com.gymlog.app\"")),
            Case("watchapp lists the new package", pebble.contains("\"package\": \"io.github.endruch.bodylog\"")),

            Case("watchapp still lists the old package", pebble.contains("\"package\": \"com.gymlog.app\"")),

            Case(
                "new package is listed before the old one",
                pebble.indexOf("\"io.github.endruch.bodylog\"").let { it >= 0 && it < pebble.indexOf("\"com.gymlog.app\"") },
            ),
        )
        for (c in cases) assertTrue(c.name, c.ok)
    }
}
