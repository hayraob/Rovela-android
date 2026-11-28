package com.silentdt.rovela

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class AndroidManifestLauncherTest {

    private fun resolveManifestFile(): File {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("AndroidManifest.xml not found in working directory ${File(".").absolutePath}")
    }

    @Test
    fun manifestDeclaresStandardLauncherCategoryAndDisablesCloudBackup() {
        val manifestFile = resolveManifestFile()
        val rawXml = manifestFile.readText(Charsets.UTF_8)

        assertFalse(
            "AndroidManifest.xml must not use invalid CATEGORY_LAUNCHER category",
            rawXml.contains("android.intent.category.CATEGORY_LAUNCHER"),
        )

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val document = factory.newDocumentBuilder().parse(manifestFile)
        val androidNs = "http://schemas.android.com/apk/res/android"

        val applicationNode = document.getElementsByTagName("application").item(0) as Element
        assertEquals(
            "android:allowBackup must remain false for offline financial privacy",
            "false",
            applicationNode.getAttributeNS(androidNs, "allowBackup"),
        )

        val activities = document.getElementsByTagName("activity")
        var foundMainLauncherActivity = false

        for (i in 0 until activities.length) {
            val activity = activities.item(i) as Element
            val activityName = activity.getAttributeNS(androidNs, "name")
            val exported = activity.getAttributeNS(androidNs, "exported")
            val filters = activity.getElementsByTagName("intent-filter")
            for (j in 0 until filters.length) {
                val filter = filters.item(j) as Element
                val actions = filter.getElementsByTagName("action")
                val categories = filter.getElementsByTagName("category")

                var hasMain = false
                for (k in 0 until actions.length) {
                    val action = actions.item(k) as Element
                    if (action.getAttributeNS(androidNs, "name") == "android.intent.action.MAIN") {
                        hasMain = true
                    }
                }

                var hasLauncher = false
                for (k in 0 until categories.length) {
                    val category = categories.item(k) as Element
                    if (category.getAttributeNS(androidNs, "name") == "android.intent.category.LAUNCHER") {
                        hasLauncher = true
                    }
                }

                if (hasMain && hasLauncher) {
                    assertEquals(
                        "Launcher activity $activityName must declare android:exported=\"true\"",
                        "true",
                        exported,
                    )
                    foundMainLauncherActivity = true
                }
            }
        }

        assertTrue(
            "AndroidManifest.xml must declare a MAIN/LAUNCHER activity",
            foundMainLauncherActivity,
        )
    }
}
