package com.xiaoying.journal

data class YingMemoryProposalCandidate(
    val category: String,
    val text: String,
    val importance: Int = 3,
)

object YingAutomaticMemoryExtractor {
    private val EXPLICIT = Regex(
        """^(?:请|麻烦|帮我)?\s*(?:记住|记一下|"""+ 
            """remember(?:\s+that)?)\s*[:：,，]?\s*(.+)$""",
        RegexOption.IGNORE_CASE,
    )
    private val PERSISTENT = Regex(
        """(?:以后(?:都|请|一直|按|用|不要|别)|今后|从今往后|"""+
            """我通常|我习惯|我喜欢|我不喜欢|我偏好|我更喜欢|"""+
            """请默认|默认(?:用|使用|按)|"""+
            """prefer|usually|from now on|i like|i don't like)""",
        RegexOption.IGNORE_CASE,
    )
    private val TRANSIENT = Regex(
        """(?:今天|今晚|明天|这次|这回|待会|等会|现在|刚刚|刚才|"""+
            """today|tonight|tomorrow|this time|right now)""",
        RegexOption.IGNORE_CASE,
    )
    private val SENSITIVE = Regex(
        """(?:密码|口令|验证码|银行卡|身份证|护照号|手机号|电话号码|"""+
            """家庭住址|住址|病史|病情|医院|用药|药物|抑郁|焦虑|"""+
            """token|password|passcode|secret|api\s*key|"""+
            """credit card|bank account)""",
        RegexOption.IGNORE_CASE,
    )
    private val QUESTION = Regex(
        """(?:吗|呢|是不是|能不能|可不可以|要不要|怎么办|怎么|"""+
            """如何|为什么|什么)[？?]?$|[？?]$""",
    )
    private val PREFERENCE = Regex(
        """(?:喜欢|不喜欢|偏好|更喜欢|习惯|通常|默认|以后|"""+
            """prefer|usually|like|always)""",
        RegexOption.IGNORE_CASE,
    )
    private val PROJECT = Regex(
        """(?:项目|project|创作|写作|排版|模板|工作流)""",
        RegexOption.IGNORE_CASE,
    )

    fun fromUserPrompt(prompt: String): YingMemoryProposalCandidate? {
        val normalized = prompt.trim()
            .replace(Regex("\\s+"), " ")
            .take(MAX_PROMPT_CHARS)
        if (normalized.isBlank()) return null
        val explicit = EXPLICIT.find(normalized)
            ?.groupValues
            ?.get(1)
            ?.trim()
            .orEmpty()
        if (
            explicit.isBlank() &&
            !PERSISTENT.containsMatchIn(normalized)
        ) {
            return null
        }
        val candidate = (
            if (explicit.isNotBlank()) explicit else normalized
            ).trim()
            .trim('"', '\'', '“', '”', '「', '」')
        if (candidate.length !in MIN_TEXT_CHARS..MAX_TEXT_CHARS) {
            return null
        }
        if (
            SENSITIVE.containsMatchIn(candidate) ||
            QUESTION.containsMatchIn(candidate)
        ) {
            return null
        }
        if (
            explicit.isBlank() &&
            TRANSIENT.containsMatchIn(candidate)
        ) {
            return null
        }
        val category = when {
            PREFERENCE.containsMatchIn(candidate) -> "preference"
            PROJECT.containsMatchIn(candidate) -> "project"
            else -> "fact"
        }
        return YingMemoryProposalCandidate(
            category = category,
            text = candidate,
            importance = if (category == "preference") 4 else 3,
        )
    }

    private const val MAX_PROMPT_CHARS = 600
    private const val MIN_TEXT_CHARS = 4
    private const val MAX_TEXT_CHARS = 240
}
