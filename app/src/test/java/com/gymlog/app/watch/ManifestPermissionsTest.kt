package com.gymlog.app.watch

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class ManifestPermissionsTest {
    @Test
    fun `manifest declares no bluetooth permission`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(
            "no BLUETOOTH* permission may be requested",
            Regex("android\\.permission\\.BLUETOOTH").containsMatchIn(manifest),
        )
    }
}
