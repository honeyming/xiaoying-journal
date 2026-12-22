package com.xiaoying.journal

sealed interface YingVoiceRoute {
    data object Conversation : YingVoiceRoute

    data class JournalAction(
        val transcript: String,
    ) : YingVoiceRoute
}

object YingVoiceActionGate {
    private val negated = Regex(
        """^\s*(不要|别|不用|先不要|暂时不要|don't|do not|never)""",
        RegexOption.IGNORE_CASE,
    )
    private val chineseCommand = Regex(
        """^\s*(?:""" +
            """(润色|美化|排版|重排|改写|修改|删除|删掉|总结|摘要|""" +
            """列(个)?目录|生成目录|加小标题|套用|应用.*模板|""" +
            """搜索|查找|发布|保存)""" +
            """|(?:(?:请|麻烦|帮我|能不能|可以|给我|给这篇|给这个)""" +
            """\s*(?:把|将)?|(?:把|将))\s*[^，。,.!?！？\n]{0,10}""" +
            """(润色|美化|排版|重排|改写|修改|删除|删掉|总结|摘要|""" +
            """列(个)?目录|生成目录|加小标题|套用|应用.*模板|""" +
            """搜索|查找|发布|保存))""",
    )
    private val chineseHelp = Regex(
        """(帮我|请帮我|麻烦你).*""" +
            """(润色|美化|排版|重排|改写|修改|删除|删掉|总结|""" +
            """摘要|目录|小标题|模板|搜索|查找|发布|保存)""",
    )
    private val englishCommand = Regex(
        """^\s*(please\s+)?(polish|rewrite|edit|revise|summari[sz]e|""" +
            """delete|remove|search|find|publish|save|format|beautify|""" +
            """re-?layout|apply\s+(a\s+)?template|""" +
            """create\s+(an?\s+)?outline)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val englishHelp = Regex(
        """\b(can you|could you|would you|help me|i want you to)\b""" +
            """.*\b(polish|rewrite|edit|revise|summari[sz]e|delete|""" +
            """remove|search|find|publish|save|format|beautify|""" +
            """re-?layout|apply\s+(a\s+)?template)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun route(transcript: String): YingVoiceRoute {
        val clean = transcript.trim()
        if (clean.isEmpty() || negated.containsMatchIn(clean)) {
            return YingVoiceRoute.Conversation
        }
        val asksForAction =
            chineseCommand.containsMatchIn(clean) ||
                chineseHelp.containsMatchIn(clean) ||
                englishCommand.containsMatchIn(clean) ||
                englishHelp.containsMatchIn(clean)
        return if (asksForAction) {
            YingVoiceRoute.JournalAction(clean)
        } else {
            YingVoiceRoute.Conversation
        }
    }
}
