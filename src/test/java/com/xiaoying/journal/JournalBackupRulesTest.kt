package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalBackupRulesTest {
    @Test
    fun automaticBackupsExcludeApplicationSecrets() {
        listOf(
            "src/main/res/xml/journal_backup_rules.xml",
            "src/main/res/xml/journal_data_extraction_rules.xml",
        ).forEach { path ->
            val xml = File(path).readText()
            assertTrue("$path should include the journal database", xml.contains("domain=\"database\""))
            assertFalse(
                "$path must not include journal-settings.xml",
                xml.contains("journal-settings.xml"),
            )
            assertFalse(
                "$path must not include every shared preference",
                xml.contains("domain=\"sharedpref\" path=\".\""),
            )
            assertTrue(
                "$path should retain the non-secret upgrade checkpoint",
                xml.contains("journal-upgrade-guard.xml"),
            )
        }
    }
}
