package com.xiaoying.journal

import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YingLocalActionPlannerTest {
    private val now = ZonedDateTime.of(
        2026,
        11,
        30,
        9,
        0,
        0,
        0,
        ZoneId.of("Asia/Shanghai"),
    )

    @Test
    fun plansChineseReminderWithLocalDateAndTime() {
        val plan = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "明天上午10点提醒我带身份证",
            ),
            context(),
        )

        assertEquals("create_reminder", plan?.tool)
        assertEquals(
            "带身份证",
            plan?.arguments?.getString("text"),
        )
        assertEquals(
            "2026-12-01T10:00:00+08:00",
            plan?.arguments?.getString("dueAt"),
        )
    }

    @Test
    fun plansEnglishReminder() {
        val plan = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "Tomorrow at 3pm remind me to bring my ID.",
            ),
            context(),
        )

        assertEquals("create_reminder", plan?.tool)
        assertEquals("bring my ID", plan?.arguments?.getString("text"))
        assertEquals(
            "2026-12-01T15:00:00+08:00",
            plan?.arguments?.getString("dueAt"),
        )
    }

    @Test
    fun plansStandaloneTaskWithOptionalDueTime() {
        val plan = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "Create a task to bring my ID tomorrow at 10am.",
            ),
            context(),
        )

        assertEquals("create_task", plan?.tool)
        assertEquals(
            "bring my ID",
            plan?.arguments?.getString("title"),
        )
        assertEquals(
            "2026-12-01T10:00:00+08:00",
            plan?.arguments?.getString("dueAt"),
        )
    }

    @Test
    fun plansHtmlExportOnlyForCurrentPost() {
        assertNull(
            YingLocalActionPlanner.plan(
                JSONObject().put("prompt", "Export HTML"),
                context(),
            ),
        )
        val plan = YingLocalActionPlanner.plan(
            JSONObject()
                .put("prompt", "Export this post as HTML")
                .put("entryId", "entry-1"),
            context(),
        )

        assertEquals("export_html", plan?.tool)
        assertEquals("entry-1", plan?.arguments?.getString("entryId"))
    }

    @Test
    fun plansMarkdownExportOnlyForCurrentPost() {
        assertNull(
            YingLocalActionPlanner.plan(
                JSONObject().put("prompt", "Export Markdown"),
                context(),
            ),
        )
        val plan = YingLocalActionPlanner.plan(
            JSONObject()
                .put("prompt", "Export this post as Markdown")
                .put("entryId", "entry-1"),
            context(),
        )

        assertEquals("export_markdown", plan?.tool)
        assertEquals("entry-1", plan?.arguments?.getString("entryId"))
    }

    @Test
    fun plansExplicitWebStyleCapture() {
        val plan = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "Capture the layout style from https://example.com/article.",
            ),
            context(),
        )

        assertEquals("capture_web_style", plan?.tool)
        assertEquals(
            "https://example.com/article",
            plan?.arguments?.getString("url"),
        )
    }

    @Test
    fun plansScreenshotTemplateAndElementCapture() {
        val request = JSONObject()
            .put(
                "prompt",
                "把这张图做成名为“清新卡片”的可复用元素",
            )
            .put(
                "attachments",
                JSONArray().put(
                    JSONObject()
                        .put("name", "reference.jpg")
                        .put("mimeType", "image/jpeg")
                        .put("path", "/phone/cache/reference.jpg"),
                ),
            )

        val plan = YingLocalActionPlanner.plan(request, context())

        assertEquals("capture_style_reference", plan?.tool)
        assertEquals(
            "/phone/cache/reference.jpg",
            plan?.arguments?.getString("path"),
        )
        assertEquals("component", plan?.arguments?.getString("scope"))
        assertEquals(
            "清新卡片",
            plan?.arguments?.getString("requestedName"),
        )
        assertEquals(true, plan?.arguments?.getBoolean("autoSave"))
    }

    @Test
    fun readsANaturalLanguageStyleName() {
        val plan = YingLocalActionPlanner.plan(
            JSONObject()
                .put(
                    "prompt",
                    "把这张图保存成模板，名字叫 青岚图文",
                )
                .put(
                    "attachments",
                    JSONArray().put(
                        JSONObject()
                            .put("name", "reference.jpg")
                            .put("mimeType", "image/jpeg")
                            .put("path", "/phone/cache/reference.jpg"),
                    ),
                ),
            context(),
        )

        assertEquals("capture_style_reference", plan?.tool)
        assertEquals(
            "青岚图文",
            plan?.arguments?.getString("requestedName"),
        )
    }

    @Test
    fun plansMemoryForCurrentMonth() {
        val plan = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "Create a memory album for this month",
            ),
            context(),
        )

        assertEquals("create_memory_album", plan?.tool)
        assertEquals("2026-11-01", plan?.arguments?.getString("startDate"))
        assertEquals("2026-11-30", plan?.arguments?.getString("endDate"))
    }

    @Test
    fun plansCatalogAndGithubSkillInstallationLocally() {
        val catalog = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "安装 Daily Reflection skill",
            ),
            context(),
        )
        val github = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "从 GitHub 安装这个 Skill https://github.com/anthropics/skills",
            ),
            context(),
        )
        val baoyu = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "安装 baoyu-skills 里适合公众号排版的 skill",
            ),
            context(),
        )
        val notebook = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                "安装乔木的 NotebookLM skill",
            ),
            context(),
        )

        assertEquals("skill_install_catalog", catalog?.tool)
        assertEquals(
            "daily-reflection",
            catalog?.arguments?.getString("id"),
        )
        assertEquals("skill_install_github", github?.tool)
        assertEquals(
            "https://github.com/anthropics/skills",
            github?.arguments?.getString("repo"),
        )
        assertEquals("skill_install_catalog", baoyu?.tool)
        assertEquals(
            "editorial-studio",
            baoyu?.arguments?.getString("id"),
        )
        assertEquals("skill_install_catalog", notebook?.tool)
        assertEquals(
            "source-study-kit",
            notebook?.arguments?.getString("id"),
        )
    }

    @Test
    fun plansExplicitLocalReadToolsWithoutModelGuessing() {
        assertEquals(
            "list_tasks",
            YingLocalActionPlanner.plan(
                JSONObject().put(
                    "prompt",
                    "Use the list_tasks tool now.",
                ),
                context(),
            )?.tool,
        )
        assertEquals(
            "list_routes",
            YingLocalActionPlanner.plan(
                JSONObject().put("prompt", "查看我的路线"),
                context(),
            )?.tool,
        )
        val calendar = YingLocalActionPlanner.plan(
            JSONObject().put("prompt", "查看这个月的日程"),
            context(),
        )
        assertEquals("list_calendar_events", calendar?.tool)
        assertEquals(
            "2026-11-01",
            calendar?.arguments?.getString("startDate"),
        )
        assertEquals(
            "2026-11-30",
            calendar?.arguments?.getString("endDate"),
        )
    }

    @Test
    fun turnsThePreviousAnswerIntoAReviewableDraft() {
        val conversation = org.json.JSONArray()
            .put(
                JSONObject()
                    .put("role", "user")
                    .put("content", "用 Travel Recap 整理潮白河摩旅"),
            )
            .put(
                JSONObject()
                    .put("role", "assistant")
                    .put(
                        "content",
                        """
                        潮白河 · Travel Recap
                        来自本机真实路线和地点记录：
                        - [J1] 2026-11-26 · 潮白河 · 56.0 km
                          上午理发后沿右堤路骑行。
                        需要我把这段整理成一篇新随记草稿吗？
                        """.trimIndent(),
                    ),
            )

        val action = YingLocalActionPlanner.plan(
            JSONObject().put("prompt", "写草稿"),
            context().put("conversation", conversation),
        )

        assertEquals("stage_new_note", action?.tool)
        assertEquals(
            "潮白河摩旅回顾",
            action?.arguments?.getString("title"),
        )
        val body = action?.arguments?.getString("body").orEmpty()
        assertTrue(body.contains("56.0 km"))
        assertFalse(body.contains("[J1]"))
        assertFalse(body.contains("需要我"))
    }

    @Test
    fun explicitLocalDraftDoesNotNeedTheModel() {
        val action = YingLocalActionPlanner.plan(
            JSONObject().put(
                "prompt",
                """
                    创建一个只存本机的草稿，不发布。
                    标题：冬日晚风
                    正文：天刚擦黑，风从街角吹过来。
                    标签：随记，冬夜
                """.trimIndent(),
            ),
            context(),
        )

        assertEquals("stage_new_note", action?.tool)
        assertEquals("冬日晚风", action?.arguments?.getString("title"))
        assertEquals(
            "天刚擦黑，风从街角吹过来。",
            action?.arguments?.getString("body"),
        )
        val tags = action?.arguments?.getJSONArray("tags")
        assertEquals("随记", tags?.getString(0))
        assertEquals("冬夜", tags?.getString(1))
    }

    @Test
    fun confirmationBuildsTheMostRecentNonPlanDraft() {
        val conversation = org.json.JSONArray()
            .put(
                JSONObject()
                    .put("role", "assistant")
                    .put(
                        "content",
                        "---\n**雨巷清晨**\n\n巷子湿着，灯光在雨雾里晕开。" +
                            "我慢慢走着，心里有一点安静的欢喜。\n---",
                    ),
            )
            .put(
                JSONObject()
                    .put("role", "assistant")
                    .put(
                        "content",
                        "---\n**另一篇**\n\n这是另一篇更晚的短文，" +
                            "内容很长但不应该被这次确认选中。\n---",
                    ),
            )
            .put(
                JSONObject()
                    .put("role", "user")
                    .put("content", "可以"),
            )
            .put(
                JSONObject()
                    .put("role", "assistant")
                    .put(
                        "content",
                        "马哥，草稿计划已列好：标题「雨巷清晨」。" +
                            "说一声「建」，我就创建。",
                    ),
            )

        val action = YingLocalActionPlanner.plan(
            JSONObject().put("prompt", "建"),
            context().put("conversation", conversation),
        )

        assertEquals("stage_new_note", action?.tool)
        assertEquals("雨巷清晨", action?.arguments?.getString("title"))
        assertTrue(
            action?.arguments?.getString("body")
                ?.contains("灯光在雨雾里晕开") == true,
        )
    }

    @Test
    fun aGenericConfirmationWithoutDraftPlanDoesNotCreateADraft() {
        val conversation = org.json.JSONArray().put(
            JSONObject()
                .put("role", "assistant")
                .put(
                    "content",
                    "这是一段普通的回答，没有提出任何随记草稿计划。" +
                        "它应该保持为普通对话。",
                ),
        )

        val action = YingLocalActionPlanner.plan(
            JSONObject().put("prompt", "可以"),
            context().put("conversation", conversation),
        )

        assertEquals(null, action)
    }

    @Test
    fun plansEditorLayoutFromTheCurrentSnapshot() {
        val request = JSONObject()
            .put("prompt", "帮我排版布局")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val plan = action?.arguments?.getJSONObject("plan")
        assertEquals(1, plan?.getInt("version"))
        val operations = plan?.getJSONArray("operations") ?: error("No operations")
        assertEquals("set_theme", operations.getJSONObject(0).getString("op"))
        assertEquals("set_block_type", operations.getJSONObject(1).getString("op"))
        assertEquals(
            "blk-title",
            operations.getJSONObject(1).getString("blockId"),
        )
        assertEquals(
            "carousel",
            operations.getJSONObject(3).getString("layout"),
        )
        assertEquals(
            "closing",
            operations.getJSONObject(4).getString("role"),
        )
        assertEquals(
            1,
            (0 until operations.length()).count {
                operations.getJSONObject(it).getString("op") in
                    setOf("set_theme", "run_smart_layout")
            },
        )
    }

    @Test
    fun polishAndLayoutRequestLeavesTextWorkToTheModel() {
        val request = JSONObject()
            .put("prompt", "润色这篇文章，然后用紧凑模板排版并加些元素")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        assertNull(YingLocalActionPlanner.plan(request, context()))
    }

    @Test
    fun plansCurrentPostAdaptationIntoATravelStoryTemplate() {
        val request = JSONObject()
            .put("prompt", "内容写好了，帮我把当前帖子套用游记模板")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("apply_page_template", operation?.getString("op"))
        assertEquals("travel-story", operation?.getString("templateId"))
        assertEquals("light", operation?.getString("colorMode"))
    }

    @Test
    fun plansCurrentPostAdaptationIntoSakuraFusion() {
        val request = JSONObject()
            .put("prompt", "内容写好了，帮我套用小樱融合模板")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        val operations = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?: error("No operations")
        assertEquals("apply_page_template", operation?.getString("op"))
        assertEquals("fused-journal", operation?.getString("templateId"))
        assertTrue(operations.length() > 1)
        assertTrue(
            (0 until operations.length()).any {
                operations.getJSONObject(it).getString("op") ==
                    "apply_safe_polish"
            },
        )
    }

    @Test
    fun explicitNewTemplateNamesUseTheirOwnAdapters() {
        val cases = linkedMapOf(
            "内容写好了，请套用 Sakura Fusion v2 模板" to "sakura-fusion-v2",
            "内容写好了，请套用 Sakura Daybook 模板" to "sakura-daybook",
            "内容写好了，请套用 Daily Leaf 模板" to "daily-leaf",
            "内容写好了，请套用 Roadbook 路线手帐模板" to "roadbook",
            "内容写好了，请套用 31 区块融合模板" to "sakura-fusion-v2",
            "内容写好了，请套用 Moto Tour 摩旅手札模板" to "moto-tour",
            "内容写好了，请套用 Coffee Notes 咖啡手札模板" to "coffee-notes",
        )
        cases.forEach { (prompt, expected) ->
            val request = JSONObject()
                .put("prompt", prompt)
                .put("page", "editor")
                .put("editorSnapshot", editorSnapshot())

            val action = YingLocalActionPlanner.plan(request, context())
            val operations = action?.arguments
                ?.getJSONObject("plan")
                ?.getJSONArray("operations")
            val operation = operations?.optJSONObject(0)

            assertEquals(prompt, "apply_page_template", operation?.optString("op"))
            assertEquals(prompt, expected, operation?.optString("templateId"))
            assertEquals(
                "$expected should rely on its own page adapter",
                1,
                operations?.length(),
            )
        }
    }

    @Test
    fun explicitTemplateAndModifierOutrankGenericRelayout() {
        val request = JSONObject()
            .put(
                "prompt",
                "重新排版，保持更克制，保持刚才删掉的停靠模块不要恢复，用 Moto Tour 的剩余原生模块重新安排。",
            )
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())
        val operations = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
        val operation = operations?.optJSONObject(0)

        assertEquals("apply_page_template", operation?.optString("op"))
        assertEquals("moto-tour", operation?.optString("templateId"))
        assertEquals("restrained", operation?.optString("designIntent"))
    }

    @Test
    fun smartLayoutUsesSakuraFusionWhenAvailable() {
        val request = JSONObject()
            .put("prompt", "帮我智能排版")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("apply_page_template", operation?.getString("op"))
        assertEquals("fused-journal", operation?.getString("templateId"))
    }

    @Test
    fun smartLayoutDefersToTheModelWhenTheDesignGateIsClose() {
        val snapshot = editorSnapshot().put(
            "designGate",
            JSONObject().put("requiresModelChoice", true),
        )
        val request = JSONObject()
            .put("prompt", "帮我智能排版")
            .put("page", "editor")
            .put("editorSnapshot", snapshot)

        assertNull(YingLocalActionPlanner.plan(request, context()))
    }

    @Test
    fun finishPostDefersToOnePassModelPlanning() {
        val request = JSONObject()
            .put(
                "prompt",
                "Finish post: complete structure and light page styling " +
                    "without altering facts.",
            )
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        assertNull(YingLocalActionPlanner.plan(request, context()))
    }

    @Test
    fun finishPostPromptContainingPlainInstructionsStillDefersToModel() {
        val request = JSONObject()
            .put(
                "prompt",
                "Finish post。作为 Ying Editorial Director 与 Layout Director，" +
                    "返回完整计划。Plain 路径：当内容适合时回到 Plain，" +
                    "Plain 路径不要再加 apply_page_template。",
            )
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        assertNull(YingLocalActionPlanner.plan(request, context()))
    }

    @Test
    fun intelligentOneClickLayoutAlwaysDefersToTheModel() {
        val request = JSONObject()
            .put(
                "prompt",
                "Finish post。根据全部模板和偏好自主选择模板。" +
                    "若当前已有页面模板，用 remove_page_format 回到 Plain；" +
                    "Plain 路径不要再加 apply_page_template。",
            )
            .put("page", "editor")
            .put("oneClickLayout", true)
            .put("editorSnapshot", editorSnapshot())

        assertNull(YingLocalActionPlanner.plan(request, context()))
    }

    @Test
    fun protectedFullPolishAlwaysDefersToTheModel() {
        val request = JSONObject()
            .put(
                "prompt",
                "全文改写并润色这篇文章，Polish every block without dropping text.",
            )
            .put("page", "editor")
            .put("fullPolish", true)
            .put("editorSnapshot", editorSnapshot())

        assertNull(YingLocalActionPlanner.plan(request, context()))
    }

    @Test
    fun naturalBeautifyRequestUsesSakuraFusion() {
        val request = JSONObject()
            .put("prompt", "帮我把这篇帖子自动美化一下")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("apply_page_template", operation?.getString("op"))
        assertEquals("fused-journal", operation?.getString("templateId"))
    }

    @Test
    fun refinementKeepsTheCurrentTemplateAndAddsIntent() {
        val request = JSONObject()
            .put("prompt", "把这一版改得更克制一点")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("apply_page_template", operation?.getString("op"))
        assertEquals("fused-journal", operation?.getString("templateId"))
        assertEquals("restrained", operation?.getString("designIntent"))
    }

    @Test
    fun redoSelectsTheNextRankedDesign() {
        val request = JSONObject()
            .put("prompt", "这版不满意，重做")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("travel-story", operation?.getString("templateId"))
        assertEquals("redo", operation?.getString("designIntent"))
    }

    @Test
    fun naturalSwitchTemplateOrLayoutRequestsSelectADifferentDesign() {
        for (prompt in listOf(
            "不满意，换个模板",
            "换个排版试试",
            "重新排版",
            "调整一下排版",
            "再来一版",
        )) {
            val request = JSONObject()
                .put("prompt", prompt)
                .put("page", "editor")
                .put("editorSnapshot", editorSnapshot())

            val action = YingLocalActionPlanner.plan(request, context())

            assertEquals(prompt, "stage_editor_plan", action?.tool)
            val operation = action?.arguments
                ?.getJSONObject("plan")
                ?.getJSONArray("operations")
                ?.getJSONObject(0)
            assertEquals(prompt, "apply_page_template", operation?.getString("op"))
            assertEquals(prompt, "travel-story", operation?.getString("templateId"))
            assertEquals(prompt, "redo", operation?.getString("designIntent"))
        }
    }

    @Test
    fun removesWholePageFormattingForPlain() {
        val request = JSONObject()
            .put("prompt", "去掉这篇帖子的格式，恢复 plain")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("remove_page_format", operation?.getString("op"))
    }

    @Test
    fun deepRedesignUsesTheStructuredDesignJuryWinner() {
        val request = JSONObject()
            .put("prompt", "做一次设计评审，然后深度重做")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("travel-story", operation?.getString("templateId"))
        assertEquals("redo", operation?.getString("designIntent"))
    }

    @Test
    fun smartPageQuickActionUsesSakuraFusion() {
        val request = JSONObject()
            .put(
                "prompt",
                "Act as Ying Layout Director for this post. " +
                    "Choose the single most appropriate page template.",
            )
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("apply_page_template", operation?.getString("op"))
        assertEquals("fused-journal", operation?.getString("templateId"))
    }

    @Test
    fun removesTheLeadParagraphVerticalLine() {
        val request = JSONObject()
            .put("prompt", "帮我把段落前面的竖线取消")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operations = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?: error("No operations")
        assertEquals(2, operations.length())
        assertEquals(
            "set_component_role",
            operations.getJSONObject(0).getString("op"),
        )
        assertEquals("blk-lead", operations.getJSONObject(0).getString("blockId"))
        assertEquals("", operations.getJSONObject(0).getString("role"))
        assertEquals(
            "apply_safe_polish",
            operations.getJSONObject(1).getString("op"),
        )
        assertEquals(
            "border-left:none;padding-left:0",
            operations.getJSONObject(1).getString("css"),
        )
    }

    @Test
    fun removesTheVerticalLineWhenTheSnapshotLacksTheLeadRole() {
        val snapshot = editorSnapshot()
        val lead = snapshot
            .getJSONArray("blocks")
            .getJSONObject(1)
            .put("type", "heading")
            .put("headingLevel", 1)
        lead.remove("role")
        val request = JSONObject()
            .put("prompt", "帮我把段落前面的竖线取消")
            .put("page", "editor")
            .put("editorSnapshot", snapshot)

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        assertEquals(
            "blk-lead",
            action?.arguments
                ?.getJSONObject("plan")
                ?.getJSONArray("operations")
                ?.getJSONObject(0)
                ?.getString("blockId"),
        )
    }

    @Test
    fun plansACompactLineSpacingChange() {
        val request = JSONObject()
            .put("prompt", "帮我把行间距缩小一点")
            .put("page", "editor")
            .put("editorSnapshot", editorSnapshot())

        val action = YingLocalActionPlanner.plan(request, context())

        assertEquals("stage_editor_plan", action?.tool)
        val operation = action?.arguments
            ?.getJSONObject("plan")
            ?.getJSONArray("operations")
            ?.getJSONObject(0)
        assertEquals("apply_safe_polish", operation?.getString("op"))
        assertEquals("document", operation?.getString("scope"))
        assertEquals("line-height:1.55", operation?.getString("css"))
    }

    @Test
    fun leavesOpenEndedQuestionsToTheAgent() {
        assertNull(
            YingLocalActionPlanner.plan(
                JSONObject().put(
                    "prompt",
                    "When did I remind myself to bring ID?",
                ),
                context(),
            ),
        )
    }

    private fun context(): JSONObject =
        JSONObject().put(
            "now",
            JSONObject()
                .put("localDate", now.toLocalDate().toString())
                .put("localDateTime", now.toOffsetDateTime().toString())
                .put("timezone", "Asia/Shanghai"),
        )

    private fun editorSnapshot(): JSONObject =
        JSONObject()
            .put(
                "availableThemes",
                org.json.JSONArray().put("plain").put("journal-cream"),
            )
            .put(
                "availablePageTemplates",
                org.json.JSONArray()
                    .put("fused-journal")
                    .put("sakura-fusion-v2")
                    .put("long-journal")
                    .put("travel-story")
                    .put("daily-leaf")
                    .put("roadbook")
                    .put("sakura-daybook")
                    .put("moto-tour")
                    .put("coffee-notes"),
            )
            .put("currentPageTemplateId", "fused-journal")
            .put(
                "designRecommendations",
                org.json.JSONArray()
                    .put(
                        JSONObject()
                            .put("templateId", "fused-journal")
                            .put("label", "Sakura Fusion")
                            .put("score", 92)
                            .put(
                                "reasons",
                                org.json.JSONArray()
                                    .put("long mixed prose")
                                    .put("6 media items"),
                            ),
                    )
                    .put(
                        JSONObject()
                            .put("templateId", "travel-story")
                            .put("label", "Travel story")
                            .put("score", 87)
                            .put(
                                "reasons",
                                org.json.JSONArray()
                                    .put("journey structure"),
                            ),
                    ),
            )
            .put(
                "designJury",
                JSONObject()
                    .put(
                        "winner",
                        JSONObject()
                            .put("templateId", "travel-story")
                            .put("label", "Travel story")
                            .put("intent", "restrained"),
                    )
                    .put(
                        "roles",
                        JSONObject()
                            .put(
                                "layoutDirector",
                                JSONObject()
                                    .put("choice", "travel-story")
                                    .put("score", 87),
                            )
                            .put(
                                "visualCritic",
                                JSONObject()
                                    .put("score", 91)
                                    .put("verdict", "clear and restrained"),
                            )
                            .put(
                                "integrityGuard",
                                JSONObject()
                                    .put("score", 98)
                                    .put("ok", true),
                            ),
                    ),
            )
            .put(
                "blocks",
                org.json.JSONArray()
                    .put(
                        JSONObject()
                            .put("id", "blk-title")
                            .put("type", "paragraph")
                            .put("text", "潮白河半日游"),
                    )
                    .put(
                        JSONObject()
                            .put("id", "blk-lead")
                            .put("type", "paragraph")
                            .put("role", "lead")
                            .put("text", "下午歇了半天。"),
                    )
                    .put(
                        JSONObject()
                            .put("id", "blk-gallery")
                            .put("type", "mediaGallery")
                            .put("galleryLayout", "carousel")
                            .put("mediaCount", 6),
                    )
                    .put(
                        JSONObject()
                            .put("id", "blk-closing")
                            .put("type", "paragraph")
                            .put("text", "回程时天色偏暖。"),
                    ),
            )
}
