package com.xiaoying.journal

import java.io.File
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class YingTelegramArtifactsTest {
    @Test
    fun returnsOnlyExistingFilesInsideTheYingWorkspace() {
        val root = Files.createTempDirectory("ying-artifacts").toFile()
        try {
            val workspace = File(root, "workspace").apply { mkdirs() }
            val report = File(workspace, "reports/weekly.md").apply {
                parentFile?.mkdirs()
                writeText("# Weekly")
            }
            val outside = File(root, "secret.txt").apply {
                writeText("private")
            }
            val payload = JSONObject()
                .put(
                    "result",
                    JSONObject()
                        .put("path", "reports/weekly.md")
                        .put(
                            "staged",
                            JSONArray().put(
                                JSONObject()
                                    .put("pathOut", report.absolutePath)
                                    .put("artifactPath", outside.absolutePath)
                                    .put("workspacePath", "/workspace/missing.md"),
                            ),
                        ),
                )

            val files = YingTelegramArtifactCollector.collect(
                payload,
                workspace,
            )

            assertEquals(1, files.size)
            assertEquals(report.canonicalFile, files.single())
        } finally {
            root.deleteRecursively()
        }
    }
}
