package com.xiaoying.journal

object YingInternalExpertCatalog {
    data class Expert(
        val id: String,
        val directive: String,
    )

    private val editorialPatterns = listOf(
        Regex(
            "(rewrite|edit|format|polish|revise|title|article|layout)" +
                ".*(post|note|article|draft|writing)" +
                "|(post|note|article|draft).*(rewrite|edit|format|" +
                "polish|layout)" +
                "|润色|改写|排版|标题|错别字|精简|扩写|文章|帖子",
            RegexOption.IGNORE_CASE,
        ),
    )
    private val researchPatterns = listOf(
        Regex(
            "research|cite|citation|summari[sz]e|source|pdf|document|" +
                "paper|study|研究|论文|文献|引用|总结|摘要|资料|文档",
            RegexOption.IGNORE_CASE,
        ),
    )
    private val planningPatterns = listOf(
        Regex(
            "schedule|calendar|remind|task|todolist|route|trip|" +
                "日程|日历|提醒|任务|路线|行程|导航",
            RegexOption.IGNORE_CASE,
        ),
    )
    private val workspacePatterns = listOf(
        Regex(
            "spreadsheet|xlsx|csv|docx|pptx|workspace|mind map|" +
                "表格|工作区|思维导图|文档生成",
            RegexOption.IGNORE_CASE,
        ),
    )
    private val generationPatterns = listOf(
        Regex(
            "(create|generate|export|make|produce|build).*" +
                "(pdf|docx|pptx|xlsx|spreadsheet|document|report)" +
                "|(生成|导出|制作|创建).*(pdf|docx|pptx|xlsx|表格|文档|报告)",
            RegexOption.IGNORE_CASE,
        ),
    )

    private val editorial = Expert(
        id = "editorial",
        directive =
            "Internal expert lane: editorial. Preserve every fact, name, " +
                "date, number, quote and attachment. Improve structure and " +
                "language with the fewest operations and return a " +
                "reviewable editor plan before mutating the current post.",
    )
    private val research = Expert(
        id = "research",
        directive =
            "Internal expert lane: research. open the source before " +
                "making claims, distinguish source text from synthesis, " +
                "preserve citations, and state when the source is " +
                "incomplete or inaccessible.",
    )
    private val planning = Expert(
        id = "planning",
        directive =
            "Internal expert lane: planning. Read the phone's real " +
                "calendar, tasks, places and routes before proposing a " +
                "plan. External reminders and calendar writes require " +
                "explicit confirmation.",
    )
    private val workspace = Expert(
        id = "workspace",
        directive =
            "Internal expert lane: workspace. Inspect the local file or " +
                "structure before changing it, preserve unknown fields, " +
                "and return a phone-local artifact with a clear format.",
    )
    private val general = Expert(id = "general", directive = "")

    fun route(prompt: String): Expert {
        val clean = prompt.trim()
        if (clean.isBlank()) return general
        return when {
            generationPatterns.any { it.containsMatchIn(clean) } -> workspace
            editorialPatterns.any { it.containsMatchIn(clean) } -> editorial
            researchPatterns.any { it.containsMatchIn(clean) } -> research
            planningPatterns.any { it.containsMatchIn(clean) } -> planning
            workspacePatterns.any { it.containsMatchIn(clean) } -> workspace
            else -> general
        }
    }

    fun directive(prompt: String): String = route(prompt).directive
}
