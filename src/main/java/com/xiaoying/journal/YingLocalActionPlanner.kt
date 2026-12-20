package com.xiaoying.journal

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import org.json.JSONArray
import org.json.JSONObject

data class YingLocalActionPlan(
    val tool: String,
    val effect: YingToolEffect,
    val arguments: JSONObject,
    val message: String,
)

object YingLocalActionPlanner {
    private val zone = ZoneId.of("Asia/Shanghai")

    fun plan(
        request: JSONObject,
        context: JSONObject,
    ): YingLocalActionPlan? {
        val prompt = request.optString("prompt").trim()
        if (prompt.isBlank()) return null
        // Editorial portfolio decisions and whole-post rewrites need the
        // configured model to read the full snapshot. Prompt text such as
        // "remove_page_format" is an instruction, not a local command.
        if (
            request.optBoolean("oneClickLayout", false) ||
            request.optBoolean("fullPolish", false)
        ) {
            return null
        }
        val now = runCatching {
            ZonedDateTime.parse(
                context.optJSONObject("now")
                    ?.optString("localDateTime")
                    .orEmpty(),
                DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            )
        }.getOrElse { ZonedDateTime.now(zone) }
        return installCatalogSkill(prompt)
            ?: installGithubSkill(prompt)
            ?: listLocalData(prompt, now)
            ?: explicitLocalDraft(prompt)
            ?: draftFromPreviousAnswer(prompt, context)
            ?: reminder(prompt, now)
            ?: createTask(prompt, now)
            ?: exportDocument(prompt, request)
            ?: removeEditorVerticalLine(prompt, request)
            ?: adjustEditorLineSpacing(prompt, request)
            ?: editorPageTemplate(prompt, request)
            ?: removePageFormat(prompt, request)
            ?: editorDesignJury(prompt, request)
            ?: editorDesignIntent(prompt, request)
            ?: editorLayout(prompt, request)
            ?: captureStyle(prompt, request)
            ?: memoryAlbum(prompt, now)
    }

    private fun listLocalData(
        prompt: String,
        now: ZonedDateTime,
    ): YingLocalActionPlan? {
        val lower = prompt.lowercase()
        val action = """(?:列出|查看|看看|显示|查询|list|show|read)"""
        val tool = when {
            "list_tasks" in lower ||
                Regex(
                    """(?i)$action.{0,28}(?:任务|task)""",
                ).containsMatchIn(prompt) -> "list_tasks"
            "list_places" in lower ||
                Regex(
                    """(?i)$action.{0,28}(?:地点|位置|place)""",
                ).containsMatchIn(prompt) -> "list_places"
            "list_routes" in lower ||
                Regex(
                    """(?i)$action.{0,28}(?:路线|轨迹|route)""",
                ).containsMatchIn(prompt) -> "list_routes"
            "list_calendar_events" in lower ||
                "list_calendar" in lower ||
                Regex(
                    """(?i)$action.{0,28}(?:日程|日历|calendar)""",
                ).containsMatchIn(prompt) -> "list_calendar_events"
            else -> return null
        }
        val arguments = if (tool == "list_calendar_events") {
            val date = now.toLocalDate()
            val todayOnly = Regex(
                """(?i)今天|今日|today""",
            ).containsMatchIn(prompt)
            JSONObject()
                .put(
                    "startDate",
                    if (todayOnly) {
                        date.toString()
                    } else {
                        date.withDayOfMonth(1).toString()
                    },
                )
                .put(
                    "endDate",
                    if (todayOnly) {
                        date.toString()
                    } else {
                        date.with(
                            TemporalAdjusters.lastDayOfMonth(),
                        ).toString()
                    },
                )
        } else {
            JSONObject()
        }
        return YingLocalActionPlan(
            tool = tool,
            effect = YingToolEffect.READ,
            arguments = arguments,
            message = "Reading saved phone data.",
        )
    }

    private fun draftFromPreviousAnswer(
        prompt: String,
        context: JSONObject,
    ): YingLocalActionPlan? {
        val explicitRequest = Regex(
            """(?i)写草稿|保存为草稿|创建草稿|做成帖子|写成帖子|""" +
                """create\s+(?:a\s+)?draft|save\s+(?:as\s+)?draft""",
        ).containsMatchIn(prompt)
        val confirmation = Regex(
            """(?i)^(?:建|创建|保存|存|可以|好|就这样|就这么办|""" +
                """go\s+ahead|create\s+it|save\s+it|do\s+it)[。.!！]?$""",
        ).containsMatchIn(prompt.trim())
        if (!explicitRequest && !confirmation) {
            return null
        }
        val conversation = context.optJSONArray("conversation")
            ?: return null
        val draftPlan = (conversation.length() - 1 downTo 0)
            .asSequence()
            .mapNotNull { conversation.optJSONObject(it) }
            .firstOrNull {
                it.optString("role") == "assistant" &&
                    isDraftPlan(it.optString("content"))
            }
        if (confirmation && draftPlan == null) return null
        val planTitle = draftPlan
            ?.optString("content")
            ?.let(::draftTitleFromPlan)
            .orEmpty()
        var previous = ""
        for (index in conversation.length() - 1 downTo 0) {
            val message = conversation.optJSONObject(index) ?: continue
            if (message.optString("role") != "assistant") continue
            val content = message.optString("content").trim()
            if (content.length < 40) continue
            if (isDraftPlan(content)) {
                continue
            }
            if (
                planTitle.isNotBlank() &&
                !content.contains(planTitle)
            ) {
                continue
            }
            previous = content
            break
        }
        if (previous.isBlank()) return null
        val fenced = Regex(
            """(?s)(?:^|\n)---\s*\n(.*?)\n\s*---""",
        ).find(previous)?.groupValues?.getOrNull(1)
        val body = (fenced ?: previous).lineSequence()
            .map(String::trimEnd)
            .filterNot {
                val line = it.trim()
                line.startsWith("来自本机真实路线和地点记录") ||
                    line.startsWith("说明：") ||
                    line.startsWith("需要我") ||
                    line.startsWith("回一句") ||
                    line.startsWith("配图位") ||
                    line == "---"
            }
            .joinToString("\n")
            .replace(Regex("""\[J\d+]"""), "")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
        if (body.length < 40) return null
        val title = draftTitle(fenced ?: previous).ifBlank {
            if ("Travel Recap" in previous) "潮白河摩旅回顾" else ""
        }
        return YingLocalActionPlan(
            tool = "stage_new_note",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject()
                .put("body", body)
                .apply {
                    if (title.isNotBlank()) put("title", title)
                    put("tags", JSONArray())
                },
            message = "Draft is ready for review.",
        )
    }

    private fun explicitLocalDraft(prompt: String): YingLocalActionPlan? {
        if (
            !Regex("""(?i)draft|草稿|save\s+locally|只存|本地保存""")
                .containsMatchIn(prompt)
        ) {
            return null
        }
        val title = Regex(
            """(?i)(?:标题|title)\s*[:：]\s*([^。\n]+)""",
        ).find(prompt)?.groupValues?.getOrNull(1)?.trim()
            ?.trim('"', '“', '”', '\'')
            .orEmpty()
        val body = Regex(
            """(?is)(?:正文|内容|body)\s*[:：]\s*""" +
                """(.+?)(?=\n\s*(?:标签|tags?)\s*[:：]|\z)""",
        ).find(prompt)?.groupValues?.getOrNull(1)?.trim()
            ?.trim('"', '“', '”')
            .orEmpty()
        if (body.isBlank()) return null
        val tags = Regex(
            """(?im)^\s*(?:标签|tags?)\s*[:：]\s*(.+?)\s*$""",
        ).find(prompt)?.groupValues?.getOrNull(1)
            ?.split(',', '，', '、')
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            .orEmpty()
        return YingLocalActionPlan(
            tool = "stage_new_note",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject()
                .put("body", body)
                .put("title", title.ifBlank { "Local draft" })
                .put("tags", JSONArray(tags)),
            message = "Local draft saved on this phone.",
        )
    }

    private fun isDraftPlan(content: String): Boolean =
        content.contains("草稿计划已列好") ||
            content.contains("说一声我就建") ||
            content.contains("说一声「建」")

    private fun draftTitleFromPlan(content: String): String =
        Regex("""(?:标题|title)\s*[：:]?\s*[「“"]([^」”"\n]+)""")
            .find(content)?.groupValues?.getOrNull(1)
            ?.trim()
            .orEmpty()

    private fun draftTitle(text: String): String {
        val first = text.lineSequence()
            .map(String::trim)
            .firstOrNull(String::isNotBlank)
            .orEmpty()
        return when {
            first.startsWith("#") ->
                first.dropWhile { it == '#' }.trim()
            first.startsWith("**") && first.endsWith("**") ->
                first.removePrefix("**").removeSuffix("**").trim()
            else -> ""
        }
    }

    private fun installCatalogSkill(
        prompt: String,
    ): YingLocalActionPlan? {
        if (
            !Regex("""(?i)(?:安装|添加|install|add).{0,24}(?:skill|技能)""")
                .containsMatchIn(prompt)
        ) {
            return null
        }
        val lower = prompt.lowercase()
        val catalog = YingSkillCatalog.list()
        val alias = when {
            lower.contains("baoyu") ||
                prompt.contains("宝玉") ||
                lower.contains("editorial studio") -> "editorial-studio"
            lower.contains("qiaomu") ||
                lower.contains("notebooklm") ||
                prompt.contains("乔木") ||
                lower.contains("source study kit") -> "source-study-kit"
            else -> ""
        }
        for (index in 0 until catalog.length()) {
            val item = catalog.optJSONObject(index) ?: continue
            val id = item.optString("id")
            val title = item.optString("title")
            if (
                id.isNotBlank() &&
                (
                    alias == id ||
                    lower.contains(id.lowercase()) ||
                        lower.contains(title.lowercase())
                    )
            ) {
                return YingLocalActionPlan(
                    tool = "skill_install_catalog",
                    effect = YingToolEffect.ARTIFACT,
                    arguments = JSONObject().put("id", id),
                    message = "Installing $title.",
                )
            }
        }
        return null
    }

    private fun installGithubSkill(prompt: String): YingLocalActionPlan? {
        val installIntent = Regex(
            """(?i)(?:安装|添加|install|add).{0,30}""" +
                """(?:skill|技能|github)""",
        ).containsMatchIn(prompt)
        if (!installIntent) return null
        val url = Regex("""https?://github\.com/[^\s<>"']+""")
            .find(prompt)
            ?.value
            ?.trimEnd('.', '。', ',', '，', ')', '）')
        val repo = url ?: Regex(
            """(?<![\w/])([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)(?![\w/])""",
        ).find(prompt)
            ?.groupValues
            ?.get(1)
            ?: return null
        return YingLocalActionPlan(
            tool = "skill_install_github",
            effect = YingToolEffect.ARTIFACT,
            arguments = JSONObject().put("repo", repo),
            message = "Installing a Skill from GitHub.",
        )
    }

    private fun adjustEditorLineSpacing(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        val page = request.optString("page")
        if (page != "editor" && page != "timeline-post") return null
        val lineSpacing = """(?:行间距|行距|line\s+spacing)"""
        val reduce = """(?:缩小|小一点|变小|紧凑|收紧|reduce|tighten|smaller)"""
        val increase = """(?:增大|大一点|变大|放松|增加|increase|loosen|larger)"""
        val direction = when {
            Regex(
                """(?i)(?:$reduce.{0,24}$lineSpacing|""" +
                    """$lineSpacing.{0,16}$reduce)""",
            )
                .containsMatchIn(prompt) -> "reduce"
            Regex(
                """(?i)(?:$increase.{0,24}$lineSpacing|""" +
                    """$lineSpacing.{0,16}$increase)""",
            )
                .containsMatchIn(prompt) -> "increase"
            else -> return null
        }
        val snapshot = request.optJSONObject("editorSnapshot") ?: return null
        val blocks = snapshot.optJSONArray("blocks") ?: return null
        if ((0 until blocks.length()).none {
                blocks.optJSONObject(it)?.optString("text")
                    ?.isNotBlank() == true
            }
        ) {
            return null
        }
        val lineHeight = if (direction == "reduce") "1.55" else "1.95"
        return YingLocalActionPlan(
            tool = "stage_editor_plan",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject().put(
                "plan",
                JSONObject()
                    .put("version", 1)
                    .put("scope", "document")
                    .put(
                        "summary",
                        if (direction == "reduce") {
                            "Reduce post line spacing"
                        } else {
                            "Increase post line spacing"
                        },
                    )
                    .put(
                        "operations",
                        JSONArray().put(
                            JSONObject()
                                .put("op", "apply_safe_polish")
                                .put("scope", "document")
                                .put(
                                    "css",
                                    "line-height:$lineHeight",
                                ),
                        ),
                    ),
            ),
            message = "Line spacing is ready to apply.",
        )
    }

    private fun removeEditorVerticalLine(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (request.optString("page") != "editor") return null
        val line = """(?:竖线|左边线|左侧线|左边框|vertical\s+line|left\s+border)"""
        val action = """(?:取消|去掉|删除|移除|不要|remove|delete|clear)"""
        val matched = Regex(
            """(?i)$action.{0,20}$line|$line.{0,16}$action""",
        ).containsMatchIn(prompt)
        if (!matched) return null
        val snapshot = request.optJSONObject("editorSnapshot") ?: return null
        val source = snapshot.optJSONArray("blocks") ?: return null
        val blocks = buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
        val textBlocks = blocks.filter {
            it.optString("type") in
                setOf("paragraph", "heading", "blockquote") &&
                it.optString("text").isNotBlank()
        }
        val targets = blocks.filter {
            it.optString("role") == "lead" ||
                it.optString("type") == "blockquote"
        }.ifEmpty {
            textBlocks.drop(1)
        }
        if (targets.isEmpty()) return null
        val operations = JSONArray()
        targets.take(6).forEach { block ->
            val id = block.optString("id")
            operations.put(
                JSONObject()
                    .put("op", "set_component_role")
                    .put("blockId", id)
                    .put("role", ""),
            )
            operations.put(
                JSONObject()
                    .put("op", "apply_safe_polish")
                    .put("scope", "block")
                    .put("blockId", id)
                    .put("css", "border-left:none;padding-left:0"),
            )
        }
        return YingLocalActionPlan(
            tool = "stage_editor_plan",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject().put(
                "plan",
                JSONObject()
                    .put("version", 1)
                    .put("scope", "document")
                    .put("summary", "Remove the paragraph vertical line")
                    .put("operations", operations),
            ),
            message = "The paragraph line removal is ready.",
        )
    }

    private fun editorPageTemplate(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (request.optString("page") != "editor") return null
        if (polishIntent(prompt)) return null
        val snapshot = request.optJSONObject("editorSnapshot")
            ?: return null
        val available = snapshot.optJSONArray("availablePageTemplates")
            ?: return null
        if (
            !Regex(
                """(?i)套用|应用|使用|采用|选用|改用|换回|换成|""" +
                    """安排|重排|重新排版|重新布局|模板|template|apply|use|""" +
                    """用\s*(?:moto|coffee|roadbook|travel|long|daily|""" +
                    """sakura|fused|摩旅|咖啡|樱日|叶片|路线|融合)""",
            )
                .containsMatchIn(prompt)
        ) return null
        val templateId = when {
            Regex(
                """(?i)sakura[\s-]*fusion[\s-]*v?\s*2|""" +
                    """fusion\s*v2|融合[^，。]{0,8}(?:v2|2)|31\s*(?:个)?区块""",
            ).containsMatchIn(prompt) -> "sakura-fusion-v2"
            Regex(
                """(?i)sakura[\s-]*daybook|daybook|樱日手札|日常手札""",
            ).containsMatchIn(prompt) -> "sakura-daybook"
            Regex(
                """(?i)daily[\s-]*leaf|叶片日记|叶片模板""",
            ).containsMatchIn(prompt) -> "daily-leaf"
            Regex(
                """(?i)moto[\s-]*tour|摩旅手札|摩旅手记|摩旅模板""",
            ).containsMatchIn(prompt) -> "moto-tour"
            Regex(
                """(?i)coffee[\s-]*notes?|咖啡手札|咖啡手记|咖啡模板""",
            ).containsMatchIn(prompt) -> "coffee-notes"
            Regex(
                """(?i)roadbook|路线手帐|路线手账|路书""",
            ).containsMatchIn(prompt) -> "roadbook"
            Regex(
                """(?i)travel[\s-]*story|旅行故事|游记|旅行日记""",
            ).containsMatchIn(prompt) -> "travel-story"
            Regex(
                """(?i)long[\s-]*journal|长日记|长随记|杂志日记""",
            ).containsMatchIn(prompt) -> "long-journal"
            Regex(
                """(?i)fused[\s-]*journal|融合模板|融合日记|""" +
                    """小樱模板|小樱排版|sakura[\s-]*fusion|""" +
                    """sakura\s*(?:page|template)""",
            ).containsMatchIn(prompt) -> "fused-journal"
            else -> return null
        }
        val allowed = buildSet {
            for (index in 0 until available.length()) {
                available.optString(index).trim()
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
        if (templateId !in allowed) return null
        val colorMode = if (
            Regex("""(?i)dark|深色|暗色|夜间""").containsMatchIn(prompt)
        ) "dark" else "light"
        val designIntent = when {
            Regex("""(?i)更克制|克制一点|低调|安静|restrained|quieter""")
                .containsMatchIn(prompt) -> "restrained"
            Regex("""(?i)更紧凑|紧凑一点|缩短间距|compact|tighter""")
                .containsMatchIn(prompt) -> "compact"
            Regex("""(?i)照片优先|图片优先|photo[\s-]*first|photos first""")
                .containsMatchIn(prompt) -> "photo-first"
            Regex("""(?i)文字优先|正文优先|text[\s-]*first""")
                .containsMatchIn(prompt) -> "text-first"
            else -> ""
        }
        val templateOperation = JSONObject()
            .put("op", "apply_page_template")
            .put("templateId", templateId)
            .put("colorMode", colorMode)
        if (designIntent.isNotBlank()) {
            templateOperation.put("designIntent", designIntent)
        }
        return YingLocalActionPlan(
            tool = "stage_editor_plan",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject().put(
                "plan",
                JSONObject()
                    .put("version", 1)
                    .put("scope", "document")
                    .put("summary", "Apply $templateId to the current post")
                    .put(
                        "operations",
                        designOperations(snapshot, templateOperation),
                    ),
            ),
            message = "The current post is ready for template review.",
        )
    }

    private fun designOperations(
        snapshot: JSONObject,
        templateOperation: JSONObject,
    ): JSONArray {
        val operations = JSONArray().put(templateOperation)
        if (templateOperation.optString("templateId") != "fused-journal") {
            return operations
        }
        val source = snapshot.optJSONArray("blocks") ?: return operations
        val blocks = buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
        val paragraphs = blocks.filter {
            it.optString("type") in
                setOf("paragraph", "heading") &&
                it.optString("text").isNotBlank()
        }
        val first = paragraphs.firstOrNull()
        val second = paragraphs.getOrNull(1)
        val closing = paragraphs.lastOrNull()?.takeIf {
            it.optString("id") != first?.optString("id")
        }
        val gallery = blocks.firstOrNull {
            it.optString("type") == "mediaGallery"
        }
        if (first != null) {
            operations.put(
                JSONObject()
                    .put("op", "set_block_type")
                    .put("blockId", first.optString("id"))
                    .put("type", "heading1"),
            )
        }
        if (second != null) {
            operations.put(
                JSONObject()
                    .put("op", "set_component_role")
                    .put("blockId", second.optString("id"))
                    .put("role", "lead"),
            )
        }
        if (gallery != null) {
            operations.put(
                JSONObject()
                    .put("op", "set_gallery_layout")
                    .put("blockId", gallery.optString("id"))
                    .put("layout", "carousel"),
            )
        }
        if (closing != null) {
            operations.put(
                JSONObject()
                    .put("op", "set_component_role")
                    .put("blockId", closing.optString("id"))
                    .put("role", "closing"),
            )
        }
        if (first != null) {
            operations.put(
                JSONObject()
                    .put("op", "insert_component")
                    .put("afterBlockId", first.optString("id"))
                    .put("component", "ornament"),
            )
        }
        if (second != null && gallery == null) {
            operations.put(
                JSONObject()
                    .put("op", "insert_component")
                    .put("afterBlockId", second.optString("id"))
                    .put("component", "media-slot")
                    .put(
                        "text",
                        "Photo / video slot · add here when ready",
                    ),
            )
        }
        if (paragraphs.isNotEmpty()) {
            operations.put(
                JSONObject()
                    .put("op", "apply_safe_polish")
                    .put("scope", "document")
                    .put("css", "line-height:1.62;letter-spacing:0.01em"),
            )
        }
        return operations
    }

    private fun editorLayout(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (
            request.optString("page") != "editor" ||
            !Regex("""(?i)排版|布局|美化|layout|format|beautify""")
                .containsMatchIn(prompt)
        ) {
            return null
        }
        if (polishIntent(prompt)) return null
        val snapshot = request.optJSONObject("editorSnapshot") ?: return null
        val source = snapshot.optJSONArray("blocks") ?: return null
        val pageTemplates = snapshot.optJSONArray("availablePageTemplates")
        val designAvailable = pageTemplates != null &&
            pageTemplates.length() > 0
        if (
            designAvailable &&
            Regex(
                """(?i)智能排版|智能布局|一键排版|自动排版|智能美化|""" +
                    """自动美化|美化帖子|smart\s*(?:page|layout)|""" +
                    """layout\s*director|auto\s*layout|beautify""",
            ).containsMatchIn(prompt)
        ) {
            if (
                snapshot.optJSONObject("designGate")
                    ?.optBoolean("requiresModelChoice") == true
            ) {
                return null
            }
            val available = buildSet {
                val values = snapshot.optJSONArray(
                    "availablePageTemplates",
                ) ?: return@buildSet
                for (index in 0 until values.length()) {
                    values.optString(index).trim()
                        .takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
            val recommendation = designRecommendations(snapshot)
                .firstOrNull()
            val templateId = recommendation
                ?.optString("templateId")
                .orEmpty()
                .takeIf { it in available }
                ?: return null
            val label = recommendation
                ?.optString("label")
                .orEmpty()
                .ifBlank {
                    if (templateId == "fused-journal") {
                        "Sakura Fusion"
                    } else {
                        templateId
                    }
                }
            val reasons = recommendation
                ?.optJSONArray("reasons")
                ?.let { values ->
                    buildList {
                        for (index in 0 until values.length()) {
                            values.optString(index)
                                .trim()
                                .takeIf(String::isNotBlank)
                                ?.let(::add)
                        }
                    }.take(2).joinToString(" · ")
                }
                .orEmpty()
            val summary = buildString {
                append("Ying selected ")
                append(label)
                append(" for this post")
                if (reasons.isNotBlank()) {
                    append(": ")
                    append(reasons)
                }
            }
            return YingLocalActionPlan(
                tool = "stage_editor_plan",
                effect = YingToolEffect.NOTE_MUTATION,
                arguments = JSONObject().put(
                    "plan",
                    JSONObject()
                        .put("version", 1)
                        .put("scope", "document")
                        .put(
                            "summary",
                            summary,
                        )
                        .put(
                            "operations",
                            designOperations(
                                snapshot,
                                JSONObject()
                                    .put("op", "apply_page_template")
                                    .put("templateId", templateId)
                                    .put("colorMode", "light")
                                    .put("designIntent", "balanced"),
                            ),
                        ),
                ),
                message = "$label layout is ready for review.",
            )
        }
        val blocks = buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
        val paragraphs = blocks.filter {
            it.optString("type") == "paragraph" &&
                it.optString("text").isNotBlank()
        }
        val first = paragraphs.firstOrNull() ?: return null
        val gallery = blocks.firstOrNull {
            it.optString("type") == "mediaGallery"
        }
        val second = paragraphs.getOrNull(1)
        val closing = paragraphs.lastOrNull()
            ?.takeIf { it.optString("id") != first.optString("id") }

        val themes = snapshot.optJSONArray("availableThemes")
        var theme = "journal-cream"
        if (themes != null && themes.length() > 0) {
            val available = buildList {
                for (index in 0 until themes.length()) {
                    themes.optString(index).trim()
                        .takeIf(String::isNotBlank)
                        ?.let(::add)
                }
            }
            theme = if ("journal-cream" in available) {
                "journal-cream"
            } else {
                available.firstOrNull { it != "plain" } ?: available.first()
            }
        }

        val operations = JSONArray()
            .put(
                JSONObject()
                    .put("op", "set_theme")
                    .put("themeId", theme),
            )
            .put(
                JSONObject()
                    .put("op", "set_block_type")
                    .put("blockId", first.optString("id"))
                    .put("type", "heading1"),
            )
        if (second != null) {
            operations.put(
                JSONObject()
                    .put("op", "set_component_role")
                    .put("blockId", second.optString("id"))
                    .put("role", "lead"),
            )
        }
        if (gallery != null) {
            operations.put(
                JSONObject()
                    .put("op", "set_gallery_layout")
                    .put("blockId", gallery.optString("id"))
                    .put("layout", "carousel"),
            )
        }
        if (closing != null) {
            operations.put(
                JSONObject()
                    .put("op", "set_component_role")
                    .put("blockId", closing.optString("id"))
                    .put("role", "closing"),
            )
        }
        return YingLocalActionPlan(
            tool = "stage_editor_plan",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject().put(
                "plan",
                JSONObject()
                    .put("version", 1)
                    .put("scope", "document")
                    .put("summary", "A calmer, clearer journal layout")
                    .put("operations", operations),
            ),
            message = "Layout preview is ready.",
        )
    }

    private fun polishIntent(prompt: String): Boolean =
        Regex(
            """(?i)润色|改写|重写|一键成稿|完成帖子|""" +
                """polish|rewrite|finish\s+post""",
        )
            .containsMatchIn(prompt)

    private fun editorDesignIntent(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (request.optString("page") != "editor") return null
        val snapshot = request.optJSONObject("editorSnapshot") ?: return null
        val intent = when {
            Regex("""(?i)更克制|克制一点|低调|安静|restrained|quieter""")
                .containsMatchIn(prompt) -> "restrained"
            Regex("""(?i)更紧凑|紧凑一点|缩短间距|compact|tighter""")
                .containsMatchIn(prompt) -> "compact"
            Regex("""(?i)照片优先|图片优先|photo[\s-]*first|photos first""")
                .containsMatchIn(prompt) -> "photo-first"
            Regex("""(?i)文字优先|正文优先|text[\s-]*first""")
                .containsMatchIn(prompt) -> "text-first"
            Regex(
                """(?i)重做|换一版|再来一版|重新(?:排版|布局|设计)|""" +
                    """换(?:个|一个|一种|一套|种|套)?(?:模板|排版|布局|风格)|""" +
                    """(?:修改|调整|优化)(?:一下)?(?:排版|布局|模板)|""" +
                    """这版不满意|不喜欢(?:这版|这个排版)|""" +
                    """redo|another version|relayout""",
            )
                .containsMatchIn(prompt) -> "redo"
            else -> return null
        }
        val available = buildSet {
            val values = snapshot.optJSONArray("availablePageTemplates")
                ?: return null
            for (index in 0 until values.length()) {
                values.optString(index).trim()
                    .takeIf(String::isNotBlank)
                    ?.let(::add)
            }
        }
        val recommendations = designRecommendations(snapshot)
        val current = snapshot.optString("currentPageTemplateId").trim()
        val templateId = if (intent == "redo") {
            recommendations.firstOrNull {
                it.optString("templateId") in available &&
                    it.optString("templateId") != current
            }?.optString("templateId")
        } else {
            current.takeIf { it in available }
        }?.takeIf(String::isNotBlank)
            ?: recommendations.firstOrNull {
                it.optString("templateId") in available
            }?.optString("templateId")
            ?: "fused-journal".takeIf { it in available }
            ?: return null
        val label = recommendations.firstOrNull {
            it.optString("templateId") == templateId
        }?.optString("label").orEmpty().ifBlank { templateId }
        val summary = when (intent) {
            "redo" -> "Ying reworked the page with $label"
            "restrained" -> "Ying made $label quieter and more restrained"
            "compact" -> "Ying tightened $label spacing and density"
            "photo-first" -> "Ying gave photos more priority in $label"
            "text-first" -> "Ying gave the writing priority in $label"
            else -> "Ying refined $label"
        }
        return YingLocalActionPlan(
            tool = "stage_editor_plan",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject().put(
                "plan",
                JSONObject()
                    .put("version", 1)
                    .put("scope", "document")
                    .put("summary", summary)
                    .put(
                        "operations",
                        JSONArray().put(
                            JSONObject()
                                .put("op", "apply_page_template")
                                .put("templateId", templateId)
                                .put("colorMode", "light")
                                .put("designIntent", intent),
                        ),
                    ),
            ),
            message = "$summary. Preview is ready to review.",
        )
    }

    private fun removePageFormat(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (request.optString("page") != "editor") {
            return null
        }
        val compact = prompt.trim()
        val explicit = compact.equals("plain", ignoreCase = true) ||
            compact == "纯文本" ||
            Regex(
                """(?i)(?:去掉|消除|清除|移除|取消|恢复|改为|改成|换成|转成|变成)""" +
                    """.{0,16}(?:格式|排版|纯文本|plain)|""" +
                    """(?:remove|clear|reset|convert|switch|restore|""" +
                    """back\s+to)\b.{0,24}(?:format(?:ting)?|plain(?:\s+text)?)""",
            ).containsMatchIn(prompt)
        if (!explicit) return null
        if (request.optJSONObject("editorSnapshot") == null) return null
        return YingLocalActionPlan(
            tool = "stage_editor_plan",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject().put(
                "plan",
                JSONObject()
                    .put("version", 1)
                    .put("scope", "document")
                    .put("summary", "Remove page formatting and keep the content")
                    .put(
                        "operations",
                        JSONArray().put(
                            JSONObject().put("op", "remove_page_format"),
                        ),
                    ),
            ),
            message = "Plain formatting is ready to apply.",
        )
    }

    private fun editorDesignJury(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (request.optString("page") != "editor") return null
        if (
            !Regex(
                """(?i)设计评审|深度重做|design\s+jury|""" +
                    """deep\s+redesign|多\s*agent""",
            ).containsMatchIn(prompt)
        ) {
            return null
        }
        val snapshot = request.optJSONObject("editorSnapshot") ?: return null
        val jury = snapshot.optJSONObject("designJury") ?: return null
        val winner = jury.optJSONObject("winner") ?: return null
        val templateId = winner.optString("templateId").trim()
        if (templateId.isBlank()) return null
        val current = snapshot.optString("currentPageTemplateId").trim()
        val intent = if (templateId != current) "redo" else "restrained"
        val roles = jury.optJSONObject("roles")
        val visual = roles?.optJSONObject("visualCritic")
            ?.optInt("score")
            ?: 0
        val integrity = roles?.optJSONObject("integrityGuard")
            ?.optInt("score")
            ?: 0
        val label = winner.optString("label").ifBlank { templateId }
        val summary =
            "Design Jury chose $label · visual $visual · integrity $integrity"
        return YingLocalActionPlan(
            tool = "stage_editor_plan",
            effect = YingToolEffect.NOTE_MUTATION,
            arguments = JSONObject().put(
                "plan",
                JSONObject()
                    .put("version", 1)
                    .put("scope", "document")
                    .put("summary", summary)
                    .put(
                        "operations",
                        JSONArray().put(
                            JSONObject()
                                .put("op", "apply_page_template")
                                .put("templateId", templateId)
                                .put("colorMode", "light")
                                .put("designIntent", intent),
                        ),
                    ),
            ),
            message = "$summary. Preview is ready to review.",
        )
    }

    private fun designRecommendations(
        snapshot: JSONObject,
    ): List<JSONObject> {
        val values = snapshot.optJSONArray("designRecommendations")
            ?: return emptyList()
        return buildList {
            for (index in 0 until values.length()) {
                values.optJSONObject(index)?.let(::add)
            }
        }
    }

    private fun reminder(
        prompt: String,
        now: ZonedDateTime,
    ): YingLocalActionPlan? {
        val marker = when {
            "提醒我" in prompt -> "提醒我"
            Regex("""\bremind\s+me\s+to\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(prompt) ->
                Regex("""\bremind\s+me\s+to\b""", RegexOption.IGNORE_CASE)
                    .find(prompt)
                    ?.value
                    .orEmpty()
            else -> return null
        }
        val due = parseDue(prompt, now) ?: return null
        if (!due.isAfter(now)) return null
        val title = prompt.substringAfter(marker, "")
            .replace(
                Regex("""(?i)\b(?:today|tomorrow)\b.*?\b(?:am|pm)\b\.?"""),
                "",
            )
            .trim()
            .trim('.', '。', '!', '！', ',', '，')
            .ifBlank { "Reminder" }
            .take(300)
        return YingLocalActionPlan(
            tool = "create_reminder",
            effect = YingToolEffect.EXTERNAL_ACTION,
            arguments = JSONObject()
                .put("text", title)
                .put(
                    "dueAt",
                    due.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                ),
            message =
                "Reminder ready: $title · " +
                    due.format(
                        DateTimeFormatter.ofPattern(
                            "yyyy-MM-dd HH:mm",
                        ),
                    ),
        )
    }

    private fun exportDocument(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (
            !Regex(
                """(?i)(?:导出|export).{0,20}(?:html|markdown|md)""",
            ).containsMatchIn(prompt)
        ) {
            return null
        }
        val entryId = request.optString("entryId").trim()
        if (entryId.isBlank()) return null
        val markdown = Regex(
            """(?i)markdown|\bmd\b""",
        ).containsMatchIn(prompt)
        return YingLocalActionPlan(
            tool = if (markdown) "export_markdown" else "export_html",
            effect = YingToolEffect.ARTIFACT,
            arguments = JSONObject().put("entryId", entryId),
            message = if (markdown) {
                "Markdown export is ready for this post."
            } else {
                "HTML export is ready for this post."
            },
        )
    }

    private fun createTask(
        prompt: String,
        now: ZonedDateTime,
    ): YingLocalActionPlan? {
        val english = Regex(
            """(?i)^(?:create|add|make)\s+(?:a\s+)?task\s+""" +
                """(?:to\s+)?[:：]?\s*(.+?)(?:\.\s*)?$""",
        ).find(prompt)
        val chinese = Regex(
            """(?:创建|新建|添加|记)(?:一个|个)?任务\s*[:：]?\s*(.+)$""",
        ).find(prompt)
        val match = english ?: chinese ?: return null
        val title = match.groupValues[1]
            .replace(
                Regex(
                    """(?i)\s*\b(?:today|tomorrow)\b\s+""" +
                        """(?:at\s+)?\d{1,2}(?::\d{2})?\s*(?:am|pm)\.?""",
                ),
                "",
            )
            .replace(
                Regex(
                    """\s*(?:今天|明天|后天)?\s*""" +
                        """(?:上午|下午|晚上|早上)?\s*\d{1,2}""" +
                        """\s*(?:点|时|:)\s*\d{0,2}\s*分?""",
                ),
                "",
            )
            .trim()
            .trim('.', '。', '!', '！', ',', '，')
            .take(300)
        if (title.isBlank()) return null
        val due = parseDue(prompt, now)
        return YingLocalActionPlan(
            tool = "create_task",
            effect = YingToolEffect.EXTERNAL_ACTION,
            arguments = JSONObject()
                .put("title", title)
                .apply {
                    if (due != null) {
                        put(
                            "dueAt",
                            due.format(
                                DateTimeFormatter.ISO_OFFSET_DATE_TIME,
                            ),
                        )
                    }
                },
            message = if (due == null) {
                "Task ready: $title"
            } else {
                "Task ready: $title · " +
                    due.format(
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
                    )
            },
        )
    }

    private fun captureStyle(
        prompt: String,
        request: JSONObject,
    ): YingLocalActionPlan? {
        if (
            !Regex(
                """(?i)template|style|css|html|layout|snippet|""" +
                    """模板|样式|排版|布局|样式表|组件|元素|卡片|""" +
                    """复刻|提取|扒|还原""",
            ).containsMatchIn(prompt)
        ) {
            return null
        }
        val requestedName = requestedStyleName(prompt)
        val scope = if (
            Regex("""(?i)component|element|snippet|组件|元素|卡片|按钮""")
                .containsMatchIn(prompt)
        ) {
            "component"
        } else {
            "template"
        }
        val autoSave = Regex(
            """(?i)保存|存为|存成|做成|生成|save|store|make""",
        ).containsMatchIn(prompt)
        val url = Regex("""https?://[^\s<>"']+""")
            .find(prompt)
            ?.value
            ?.trimEnd('.', '。', ',', '，', ')', '）')
        if (!url.isNullOrBlank()) {
            return YingLocalActionPlan(
                tool = "capture_web_style",
                effect = YingToolEffect.ARTIFACT,
                arguments = JSONObject()
                    .put("url", url)
                    .put("requestedName", requestedName)
                    .put("scope", "template")
                    .put("autoSave", autoSave),
                message = "Article template reference is ready.",
            )
        }
        val attachments = request.optJSONArray("attachments")
            ?: return null
        val image = (0 until attachments.length())
            .asSequence()
            .mapNotNull { attachments.optJSONObject(it) }
            .firstOrNull {
                it.optString("mimeType").startsWith("image/") &&
                    it.optString("path").isNotBlank()
            }
            ?: return null
        return YingLocalActionPlan(
            tool = "capture_style_reference",
            effect = YingToolEffect.ARTIFACT,
            arguments = JSONObject()
                .put("path", image.optString("path"))
                .put("sourceName", image.optString("name"))
                .put("requestedName", requestedName)
                .put("scope", scope)
                .put("autoSave", autoSave),
            message = if (scope == "component") {
                "Visual element reference is ready."
            } else {
                "Visual template reference is ready."
            },
        )
    }

    private fun requestedStyleName(prompt: String): String {
        val quoted = Regex("""[“"「]([^”"」]{1,80})[”"」]""")
            .find(prompt)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()
        if (quoted.isNotBlank()) return quoted
        val explicitName = Regex(
            """(?i)(?:命名为|名字叫|叫做|called|""" +
                """name(?:\s+it)?(?:\s+as)?)""" +
                """\s*[:：]?\s*([^\n，,。]{1,80})""",
        ).find(prompt)?.groupValues?.getOrNull(1)
            ?.trim()
            .orEmpty()
        if (explicitName.isNotBlank()) return explicitName
        return Regex(
            """(?i)(?:存为|保存为|保存成|存成|save\s+as)""" +
                """\s*[:：]?\s*([^\n，,。]{1,80})""",
        ).find(prompt)?.groupValues?.getOrNull(1)
            ?.trim()
            .orEmpty()
    }

    private fun memoryAlbum(
        prompt: String,
        now: ZonedDateTime,
    ): YingLocalActionPlan? {
        val matched = Regex(
            """(?i)(?:(?:创建|生成|做).{0,20}(?:纪念册|memory))|""" +
                """(?:(?:create).{0,20}(?:memory|album))""",
        ).containsMatchIn(prompt)
        if (!matched) return null
        val date = now.toLocalDate()
        val monthRange = Regex(
            """(?i)这个月|本月|this\s+month""",
        ).containsMatchIn(prompt)
        val start = if (monthRange) {
            date.withDayOfMonth(1)
        } else {
            date
        }
        val end = if (monthRange) {
            date.with(TemporalAdjusters.lastDayOfMonth())
        } else {
            date
        }
        return YingLocalActionPlan(
            tool = "create_memory_album",
            effect = YingToolEffect.ARTIFACT,
            arguments = JSONObject()
                .put("startDate", start.toString())
                .put("endDate", end.toString())
                .put("title", "小樱纪念册")
                .put("entryIds", JSONArray()),
            message = if (monthRange) {
                "Memory is ready for $start to $end."
            } else {
                "Memory is ready for $start."
            },
        )
    }

    private fun parseDue(
        prompt: String,
        now: ZonedDateTime,
    ): ZonedDateTime? {
        val english = Regex(
            """(?i)\b(today|tomorrow)?\s*(?:at\s+)?""" +
                """(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""",
        ).find(prompt)
        if (english != null) {
            val day = when (english.groupValues[1].lowercase()) {
                "tomorrow" -> now.toLocalDate().plusDays(1)
                else -> now.toLocalDate()
            }
            var hour = english.groupValues[2].toInt()
            val minute = english.groupValues[3].toIntOrNull() ?: 0
            if (english.groupValues[4].equals("pm", true) && hour < 12) {
                hour += 12
            }
            if (english.groupValues[4].equals("am", true) && hour == 12) {
                hour = 0
            }
            return candidate(day, hour, minute, now)
        }
        val chinese = Regex(
            """(今天|明天|后天)?\s*(上午|下午|晚上|早上)?""" +
                """\s*(\d{1,2})\s*(?:点|时|:)\s*(\d{1,2})?\s*分?""",
        ).find(prompt) ?: return null
        val day = when (chinese.groupValues[1]) {
            "明天" -> now.toLocalDate().plusDays(1)
            "后天" -> now.toLocalDate().plusDays(2)
            else -> now.toLocalDate()
        }
        var hour = chinese.groupValues[3].toInt()
        val minute = chinese.groupValues[4].toIntOrNull() ?: 0
        if (
            chinese.groupValues[2] in setOf("下午", "晚上") &&
            hour < 12
        ) {
            hour += 12
        }
        return candidate(day, hour, minute, now)
    }

    private fun candidate(
        date: LocalDate,
        hour: Int,
        minute: Int,
        now: ZonedDateTime,
    ): ZonedDateTime? {
        if (hour !in 0..23 || minute !in 0..59) return null
        var value = ZonedDateTime.of(
            date,
            LocalTime.of(hour, minute),
            zone,
        )
        if (value.isBefore(now) && date == now.toLocalDate()) {
            value = value.plusDays(1)
        }
        return value
    }
}
