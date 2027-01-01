package com.example.ashguard.core.security.storage

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class BackupConfigurationTest {

    @Test
    fun backupRules_excludePinRecordAndAttemptStateForApi30AndBelow() {
        val document = parseXml("backup_rules.xml")
        val excludes = document.getElementsByTagName("exclude")

        val excludedPaths = (0 until excludes.length).map { index ->
            val element = excludes.item(index) as Element
            assertEquals("file", element.getAttribute("domain"))
            element.getAttribute("path")
        }.toSet()

        assertEquals(expectedExcludedFiles(), excludedPaths)
    }

    @Test
    fun dataExtractionRules_excludePinStorageFromCloudBackupAndDeviceTransfer() {
        val document = parseXml("data_extraction_rules.xml")

        val cloudBackup = document.getElementsByTagName("cloud-backup")
            .item(0) as Element
        val deviceTransfer = document.getElementsByTagName("device-transfer")
            .item(0) as Element

        assertEquals(expectedExcludedFiles(), excludedPaths(cloudBackup))
        assertEquals(expectedExcludedFiles(), excludedPaths(deviceTransfer))
    }

    private fun excludedPaths(parent: Element): Set<String> {
        val excludes = parent.getElementsByTagName("exclude")
        return (0 until excludes.length).map { index ->
            val element = excludes.item(index) as Element
            assertEquals("file", element.getAttribute("domain"))
            element.getAttribute("path")
        }.toSet()
    }

    private fun expectedExcludedFiles(): Set<String> = setOf(
        "datastore/${PIN_RECORD_DATASTORE_NAME}.preferences_pb",
        "datastore/${PIN_ATTEMPT_DATASTORE_NAME}.preferences_pb",
    )

    private fun parseXml(fileName: String): org.w3c.dom.Document {
        val file = resolveResourceFile(fileName)
        assertTrue("Missing backup configuration: $file", file.isFile)
        return DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(file)
    }

    private fun resolveResourceFile(fileName: String): File {
        val candidates = listOf(
            File("src/main/res/xml/$fileName"),
            File("app/src/main/res/xml/$fileName"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: candidates.first()
    }
}
