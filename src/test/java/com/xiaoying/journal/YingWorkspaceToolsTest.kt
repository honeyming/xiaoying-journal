package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingWorkspaceToolsTest {
    @Test
    fun writesReadsAndFindsWorkspaceFiles() {
        val root = Files.createTempDirectory("ying-tools").toFile()
        val store = YingWorkspaceStore(root)
        val tools = YingWorkspaceTools(store)
        tools.execute(call(
            "workspace_write_text",
            YingToolEffect.ARTIFACT,
            JSONObject()
                .put("path", "notes/a.md")
                .put("text", "alpha\nbeta"),
        ))

        val read = tools.execute(call(
            "workspace_read_text",
            YingToolEffect.READ,
            JSONObject().put("path", "notes/a.md"),
        ))
        val terminal = tools.execute(call(
            "workspace_terminal",
            YingToolEffect.ARTIFACT,
            JSONObject().put("command", "grep beta notes"),
        ))

        assertEquals("alpha\nbeta", read.getString("text"))
        assertEquals(
            "notes/a.md",
            terminal
                .getJSONObject("result")
                .getJSONArray("matches")
                .getJSONObject(0)
                .getString("path"),
        )
    }

    @Test
    fun terminalSupportsBoundedFileOperations() {
        val root = Files.createTempDirectory("ying-terminal").toFile()
        val store = YingWorkspaceStore(root)
        val terminal = YingWorkspaceTerminal(store)

        terminal.execute("mkdir notes")
        store.writeText("notes/a.txt", "one\ntwo\nthree")
        val tail = terminal.execute("tail -2 notes/a.txt")
        terminal.execute("cp notes/a.txt notes/b.txt")
        terminal.execute("zip notes/archive.zip notes")
        terminal.execute("unzip notes/archive.zip unpacked")

        assertEquals("two\nthree", tail.getString("result"))
        assertEquals("one\ntwo\nthree", store.readText("notes/b.txt"))
        assertEquals("one\ntwo\nthree", store.readText("unpacked/notes/a.txt"))
    }

    @Test
    fun terminalRejectsShellSyntaxAndPathEscapes() {
        val root = Files.createTempDirectory("ying-terminal-safe").toFile()
        val terminal = YingWorkspaceTerminal(YingWorkspaceStore(root))

        assertThrows(IllegalArgumentException::class.java) {
            terminal.execute("cat a.txt | sh")
        }
        assertThrows(IllegalArgumentException::class.java) {
            terminal.execute("cat ../secret.txt")
        }
        assertThrows(IllegalArgumentException::class.java) {
            terminal.execute("cat /data/secret.txt")
        }
    }

    private fun call(
        tool: String,
        effect: YingToolEffect,
        arguments: JSONObject,
    ): YingValidatedToolCall = YingValidatedToolCall(
        YingToolCall(tool, tool, arguments),
        effect,
    )
}
