package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingSkillStoreTest {
    @Test
    fun installsEnablesDisablesAndRemovesSkill() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills").toFile(),
        )
        val bundle = JSONObject()
            .put("id", "writing.coach")
            .put("version", "1.0.0")
            .put("title", "Writing Coach")
            .put("instructions", "Use concise paragraphs.")
            .put("allowedTools", JSONArray().put("workspace_read_text"))
            .put(
                "networkDomains",
                JSONArray().put("example.com").put("*.openai.com"),
            )
            .toString()

        val installed = store.install(bundle)
        assertTrue(installed.getBoolean("enabled"))
        assertEquals(2, installed.getInt("networkDomainCount"))
        assertEquals(1, store.enabled().size)
        assertEquals(
            setOf("*.openai.com", "example.com"),
            store.find("writing.coach")?.networkDomains,
        )

        store.setEnabled("writing.coach", false)
        assertFalse(store.list().getJSONObject(0).getBoolean("enabled"))
        assertTrue(store.enabled().isEmpty())

        store.remove("writing.coach")
        assertEquals(0, store.list().length())
    }

    @Test
    fun upgradesInstalledBuiltinSkillAndPreservesDisabledState() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-builtin-upgrade").toFile(),
        )
        val legacy = JSONObject(
            YingSkillCatalog.bundle("editorial-studio").toString(),
        )
            .put("version", "1.0.0")
            .put("instructions", "Legacy editorial instructions.")
            .put("sourceRef", "")
        store.install(legacy.toString())
        store.setEnabled("editorial-studio", false)

        val synced = store.syncBuiltin(
            YingSkillCatalog.bundle("editorial-studio").toString(),
        )

        assertEquals("1.2.0", synced!!.getString("version"))
        assertFalse(synced.getBoolean("enabled"))
        store.setEnabled("editorial-studio", true)
        val current = store.find("editorial-studio")
        assertTrue(current!!.instructions.contains("quality self-check"))
        assertEquals("builtin:catalog", current.sourceRef)
    }

    @Test
    fun builtinSyncDoesNotInstallMissingOrOverwriteCustomOrRevokedSkills() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-builtin-safe").toFile(),
        )
        assertEquals(
            null,
            store.syncBuiltin(
                YingSkillCatalog.bundle("editorial-studio").toString(),
            ),
        )
        assertEquals(0, store.list().length())

        val custom = JSONObject(
            YingSkillCatalog.bundle("editorial-studio").toString(),
        )
            .put("version", "1.0.0")
            .put("instructions", "My custom editorial workflow.")
            .put("sourceRef", "github:owner/custom@commit")
        store.install(custom.toString())
        store.syncBuiltin(
            YingSkillCatalog.bundle("editorial-studio").toString(),
        )
        assertEquals(
            "My custom editorial workflow.",
            store.find("editorial-studio")!!.instructions,
        )

        val revokedStore = YingSkillStore(
            Files.createTempDirectory("ying-skills-builtin-revoked").toFile(),
        )
        val legacy = JSONObject(
            YingSkillCatalog.bundle("editorial-studio").toString(),
        )
            .put("version", "1.0.0")
            .put("sourceRef", "")
        revokedStore.install(legacy.toString())
        revokedStore.revoke("editorial-studio")
        revokedStore.syncBuiltin(
            YingSkillCatalog.bundle("editorial-studio").toString(),
        )
        val revoked = revokedStore.list().getJSONObject(0)
        assertEquals("1.0.0", revoked.getString("version"))
        assertTrue(revoked.getBoolean("revoked"))
    }

    @Test
    fun rejectsDigestMismatchAndUnknownTools() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-safe").toFile(),
        )
        val valid = JSONObject()
            .put("id", "safe")
            .put("version", "1")
            .put("title", "Safe")
            .put("instructions", "Stay bounded.")
            .put("allowedTools", JSONArray().put("workspace_list"))
            .toString()

        assertThrows(IllegalArgumentException::class.java) {
            store.install(valid, "00")
        }
        val invalidTool = JSONObject(valid)
            .put("allowedTools", JSONArray().put("run_any_code"))
            .toString()
        assertThrows(IllegalArgumentException::class.java) {
            store.install(invalidTool)
        }
    }

    @Test
    fun persistsBoundedWorkflowParametersAndRejectsUnknownOperations() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-workflow").toFile(),
        )
        val installed = store.install(
            YingSkillCatalog.bundle("weekly-review").toString(),
        )
        assertEquals("period-review", installed.getString("workflowType"))
        assertEquals(2, installed.getInt("parameterCount"))
        assertEquals(
            "period-review",
            store.find("weekly-review")?.workflow?.getString("type"),
        )

        val unsafe = YingSkillCatalog.bundle("weekly-review")
            .put(
                "workflow",
                JSONObject().put("type", "run_shell"),
            )
        assertThrows(IllegalArgumentException::class.java) {
            store.install(unsafe.toString())
        }
    }

    @Test
    fun rejectsMalformedNetworkDomains() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-domains").toFile(),
        )
        val invalid = JSONObject()
            .put("id", "unsafe-network")
            .put("version", "1")
            .put("title", "Unsafe Network")
            .put("instructions", "Read a page.")
            .put(
                "networkDomains",
                JSONArray().put("https://example.com/private"),
            )
            .toString()

        assertThrows(IllegalArgumentException::class.java) {
            store.install(invalid)
        }
    }

    @Test
    fun rejectsSilentSkillUpdatesThatAddPermissions() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-permission-update").toFile(),
        )
        val first = JSONObject()
            .put("id", "permissioned")
            .put("version", "1")
            .put("title", "Permissioned")
            .put("instructions", "Read local notes.")
            .put("allowedTools", JSONArray().put("search_notes"))
            .toString()
        store.install(first)

        val expanded = JSONObject(first)
            .put("version", "2")
            .put(
                "allowedTools",
                JSONArray().put("search_notes").put("web_fetch"),
            )
            .put("networkDomains", JSONArray().put("example.com"))
            .toString()

        assertThrows(IllegalArgumentException::class.java) {
            store.install(expanded)
        }
        val updated = store.install(expanded, permissionsApproved = true)
        assertEquals("2", updated.getString("version"))
        assertTrue(
            store.find("permissioned")!!
                .allowedTools
                .contains("web_fetch"),
        )
    }

    @Test
    fun publishesNamespacedManifestAndRequiresCredentialReview() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-credentials").toFile(),
        )
        val bundle = JSONObject()
            .put("id", "credentialed")
            .put("version", "sha-1")
            .put("title", "Credentialed")
            .put("instructions", "Read the connected service.")
            .put("allowedTools", JSONArray().put("workspace_read_text"))
            .put("sourceRef", "github:owner/repo@main")
            .put("sourceCommit", "abcdef1234567890")
            .put(
                "credentialGrants",
                JSONArray().put(
                    JSONObject()
                        .put("name", "service-token")
                        .put("purpose", "Read the selected service."),
                ),
            )
        val installed = store.install(bundle.toString())

        assertEquals("skill:credentialed", installed.getString("namespace"))
        assertEquals(1, installed.getInt("credentialCount"))
        assertEquals(
            "github:owner/repo@main",
            installed.getJSONObject("manifest")
                .getJSONObject("source")
                .getString("ref"),
        )
        assertEquals(
            "sha256:" + installed.getString("digest"),
            installed.getJSONObject("manifest").getString("digest"),
        )

        val expanded = JSONObject(bundle.toString())
            .put("version", "sha-2")
            .put(
                "credentialGrants",
                JSONArray().put(
                    JSONObject()
                        .put("name", "admin-token")
                        .put("purpose", "Change remote settings."),
                ),
            )
        assertThrows(IllegalArgumentException::class.java) {
            store.install(expanded.toString())
        }
        store.install(
            expanded.toString(),
            permissionsApproved = true,
        )
    }

    @Test
    fun revokedSkillVersionCannotBeReenabledOrReinstalled() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-revoked").toFile(),
        )
        val first = JSONObject()
            .put("id", "revoked-skill")
            .put("version", "1")
            .put("title", "Revoked Skill")
            .put("instructions", "Read local notes.")
            .put("allowedTools", JSONArray().put("search_notes"))
            .toString()
        store.install(first)

        val revoked = store.revoke("revoked-skill")
        assertTrue(revoked.getBoolean("revoked"))
        assertFalse(store.find("revoked-skill") != null)
        assertThrows(IllegalArgumentException::class.java) {
            store.setEnabled("revoked-skill", true)
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.install(first)
        }

        store.remove("revoked-skill")
        assertThrows(IllegalArgumentException::class.java) {
            store.install(first)
        }
    }

    @Test
    fun revokedSkillCanBeReplacedOnlyByAnApprovedNewVersion() {
        val store = YingSkillStore(
            Files.createTempDirectory("ying-skills-revoked-update").toFile(),
        )
        val first = JSONObject()
            .put("id", "revoked-update")
            .put("version", "1")
            .put("title", "Revoked Update")
            .put("instructions", "Read local notes.")
            .put("allowedTools", JSONArray().put("search_notes"))
            .toString()
        store.install(first)
        store.revoke("revoked-update")

        val second = JSONObject(first).put("version", "2").toString()
        assertThrows(IllegalArgumentException::class.java) {
            store.install(second)
        }
        val updated = store.install(
            second,
            permissionsApproved = true,
        )
        assertEquals("2", updated.getString("version"))
        assertFalse(updated.getBoolean("revoked"))
        assertTrue(store.find("revoked-update") != null)
    }

    @Test
    fun skillSnapshotRestoresRevocationTombstones() {
        val bundle = JSONObject()
            .put("id", "snapshot-revoked")
            .put("version", "1")
            .put("title", "Snapshot Revoked")
            .put("instructions", "Read local notes.")
            .toString()
        val source = YingSkillStore(
            Files.createTempDirectory("ying-skills-snapshot-source").toFile(),
        )
        source.install(bundle)
        source.revoke("snapshot-revoked")
        val snapshot = source.snapshotState()

        val restored = YingSkillStore(
            Files.createTempDirectory("ying-skills-snapshot-target").toFile(),
        )
        restored.restoreState(snapshot)

        assertThrows(IllegalArgumentException::class.java) {
            restored.install(bundle)
        }
    }
}
