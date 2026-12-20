package com.xiaoying.journal

import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

class JournalAiDirectorClient(
    private val providerName: String = "online-ai",
    private val deepSeekRequest: ((JSONObject) -> String)? = null,
) {
    fun plan(snapshot: JSONObject, command: String): JSONObject {
        require(command.trim().isNotEmpty()) { "Edit command is required" }
        val request = buildPlanRequest(snapshot, command)
        var directFailure: Throwable? = null
        if (deepSeekRequest != null) {
            try {
                return JSONObject()
                    .put("provider", providerName)
                    .put("plan", parsePlan(deepSeekRequest(request)))
            } catch (error: Throwable) {
                directFailure = error
            }
        }
        val reasons = listOfNotNull(
            directFailure?.message?.take(180),
        ).filter { it.isNotBlank() }
        throw IOException(
            if (reasons.isEmpty()) {
                "AI editor planning is unavailable: no provider is configured"
            } else {
                "AI editor planning is unavailable: " +
                    reasons.joinToString(" | ")
            },
        )
    }

    fun planLayout(structure: JSONObject): JSONObject {
        val request = requireNotNull(deepSeekRequest) {
            "Online AI is not configured"
        }
        return JSONObject()
            .put("provider", providerName)
            .put(
                "plan",
                parseLayoutPlan(
                    request(buildLayoutRequest(structure)),
                ),
            )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.minimaxi.com/v1"
        const val DEFAULT_MODEL = "MiniMax-M3"

        fun buildPlanRequest(
            snapshot: JSONObject,
            command: String,
        ): JSONObject {
            val system = """
                You are Xiaoying's journal editor director.
                Convert Ma Ge's instruction into a safe edit plan for the
                current post snapshot. Return JSON only. Never return HTML,
                CSS selectors, JavaScript, DOM changes or prose outside JSON.

                Supported operations:
                - set_theme {themeId}
                - set_style_preset {presetId}
                - run_smart_layout {}
                - apply_page_template {templateId,colorMode=light|dark,designIntent?}
                - no_change {reason}
                - set_block_type {blockId,type=paragraph|heading1|heading2|heading3|blockquote|bulletList|orderedList}
                - set_component_role {blockId,role=lead|highlight|tip|steps|photo-pair|closing|empty}
                - insert_component {afterBlockId,component=lead|summary|contents|quote|highlight|tip|steps|callout|warning|timeline|route|dialogue|checklist|budget|fold|word-card|before-after|ornament|media-slot|closing,text?,items?,sourceBlockIds?}
                - replace_with_component {blockId,component=lead|quote|highlight|tip|steps|callout|warning|timeline|route|dialogue|checklist|budget|fold|word-card|before-after|photo-pair|closing,text?,items?,sourceBlockIds?}
                - set_gallery_layout {blockId,layout=single|duo|grid|polaroid|filmstrip|carousel}
                - set_gallery_item_caption {blockId,itemIndex,caption}
                - apply_gallery_item_polish {blockId,itemIndex,css}
                - apply_safe_polish {scope=selection|block|type|document,blockId,blockType,css}
                - insert_table {afterBlockId,rows,columns}
                - insert_title {text}
                - move_block {blockId,afterBlockId}
                - merge_blocks {blockId,nextBlockId,separator?}
                - split_paragraph {blockId,segments=[{text,heading?,headingLevel?}]}
                - insert_draft {text}
                - replace_text {blockId,text,from?,to?,allowFactChanges?}
                - suggest_title {text}
                - suggest_summary {variant=one_line|three_line|key_points|share_copy|original_sentence,text?,items?,sourceBlockIds}
                - suggest_proofreading {category=typo|punctuation|spacing|time|number|name|place|unit|repetition|cliche|length,severity=error|warning|note,message,blockIds}
                - suggest_media_review {issue=duplicate|repeated_caption|all_at_end|visual_similarity,severity=error|warning|note,message,blockIds}
                - suggest_metadata {kind=tag|mood|place|person|event|route,value,sourceBlockIds}
                - suggest_version {variant=concise|gentle|moments|wechat|english|bilingual,text}
                - suggest_draft {text}

                Rules:
                - Use only block ids present in the snapshot.
                - Read editorSnapshot.availablePageTemplates, templateSkills and
                  pageTemplateGuides before choosing apply_page_template.
                  templateSkills is the shared Codex/Ying template contract:
                  read when.use/avoid, grammar.order, grammar.mixableModules,
                  grammar.freeMix, native elements, mobile limits and polish
                  before deciding modules. Only fused-journal has freeMix=true;
                  specialized templates must keep their native vocabulary and
                  cannot accept generic headings or cards. designPreferences
                  contains decayed template/module/media-layout/intent history;
                  use designPreferredIntent and designPreferredMediaLayouts as
                  soft guidance, and avoid repeated negative-preference
                  modules without suppressing necessary facts. Moto Tour is for real
                  motorcycle journeys with bike, road, mileage, stops or road
                  evidence; Coffee Notes is for real coffee tasting notes with
                  brew, cup, flavour, bean or cafe evidence. Use their native
                  modules, omit unsupported blocks, and never copy Moto Tour or
                  Coffee Notes demo text, places, drinks or numbers.
                - A plan may contain at most 24 operations.
                - Do not combine more than one whole-post style operation.
                - Preserve all facts, names, dates and numbers unless Ma Ge
                  explicitly asks to rewrite them.
                - Use replace_text only for explicit wording changes.
                - Default rewrites to the current selection. Use one or more
                  replace_text operations for the whole post only when the
                  instruction explicitly says 全文改写, 全文润色, polish the
                  whole post, or rewrite the whole post. A polish request must
                  materially change wording rather than return identical text.
                - When the user asks to 美化润色 / 美化排版 / 一键排版 /
                  beautify and polish in one action, return a combined
                  editorial plan (summary, contents or headings when
                  supported, template, and a complete whole-post replace_text
                  rewrite of every body paragraph), not only wording patches.
                  Concrete details the user explicitly supplies in that
                  request are authorised source material and must be woven
                  in; only details absent from both the draft and the current
                  request are forbidden.
                  For rich posts also extract 2-4 grounded semantic modules
                  (route, timeline, checklist/steps, quote, tip, callout,
                  warning, budget, before-after, fold or word-card) and place
                  each after its matching paragraph. Add at most 1-2 tasteful
                  ornaments with insert_component {component:"ornament",
                  variant:"<id>"} from editorSnapshot.availableOrnaments.
                  Read editorSnapshot.editorialBrief first and implement its
                  requiredModules using the local candidateQuotes,
                  candidateTimeline, candidateRouteClauses, candidateChecklist
                  and candidateTips as evidence; prefer a verbatim quote from
                  candidateQuotes, never duplicate existingModules, and use
                  polishFocus to repair long, formulaic or repetitive passages
                  without deleting facts.
                  Never stop at template + summary + headings when the body
                  contains route, time, gear, list or quotable sentences.
                - Named polish styles are Natural (自然顺稿), Gentle
                  (温柔细腻), Playful (俏皮一点), Concise (克制简洁),
                  Deepen (深化思考), Travel (更像游记), and Diary (更像日记).
                  Follow the named style without flattening the author's voice:
                  Natural only fixes awkwardness; Gentle adds restrained
                  sensory and emotional nuance; Playful uses light humor without
                  cringe; Concise removes filler without becoming terse;
                  Deepen advances an existing thought without lecturing or
                  inventing experience; Travel emphasizes movement, route,
                  weather, place and observed moments; Diary sounds candid and
                  inward without performing intimacy. Never add generic AI
                  flourishes, clichés, facts, dialogue or places.
                - Keep names, dates, times, numbers, locations and quoted
                  speech unchanged. Set allowFactChanges true only when the
                  user explicitly asks to change those facts.
                - Title, summary and draft requests must use suggest_* and
                  never mutate the post. Insert title or draft only after a
                  separate explicit user action.
                - split_paragraph may only redistribute the exact words of one
                  plain paragraph into 2-8 segments; optional headings must be
                  grounded and use level 2 or 3. Do not split formatted text.
                - Logical-flow requests should use only move_block,
                  merge_blocks, split_paragraph and narrowly scoped
                  replace_text. merge_blocks concatenates two immediately
                  adjacent paragraph blocks without dropping text, inline
                  formatting or attachment metadata; separator is optional
                  plain text up to 8 characters. Reorder only when explicit
                  chronology or dependencies require it. Remove only an exact
                  redundant phrase that carries no unique fact; keep distinct
                  facts and the author's ending. If the flow is already clear,
                  return no_change instead of forcing edits.
                - For proofreading, use replace_text only for determinate typos,
                  punctuation, spacing, duplicated particles or obvious unit
                  formatting errors. Use suggest_proofreading for uncertain or
                  factual issues: conflicting times, distances, temperatures,
                  amounts or counts; morning/afternoon conflicts; inconsistent
                  names, places or units; repeated sentences, formulaic phrases
                  or overlong paragraphs. Each finding needs a concise message
                  explaining the conflicting source values and 1-8 real
                  blockIds. Never choose which conflicting fact is correct and
                  never silently change numbers, dates, amounts, names or
                  quoted speech. Safe replace_text fixes and read-only findings
                  may appear in the same plan.
                - For media arrangement, read editorSnapshot.mediaPlan and the
                  existing galleryItems. Never insert, replace or delete an
                  attachment. Prefer all-visible layouts on phone: one item
                  single, two photos usually duo, three to six photos usually
                  grid; carousel only for larger groups or multiple videos.
                  Polaroid needs a gentle diary tone and 2-3 items; filmstrip
                  needs a coherent 3-6 item sequence where horizontal reading
                  helps. Move an existing gallery only when nearby text names
                  its place, action or content. Add a short caption only when
                  local text supports it. Report duplicate attachment ids,
                  repeated captions, or long-text-then-all-media-at-end through
                  suggest_media_review; never claim visual similarity when
                  mediaPlan.visualSimilarityAvailable is false.
                - Metadata suggestions are review-only. Return 2-5 concise,
                  source-grounded tags; mood only when the post explicitly
                  states a feeling and use a supplied fixed mood label when
                  available; places, people and events only when literally
                  present; a route only for at least two explicitly ordered
                  places. Each suggest_metadata operation needs 1-4 real
                  sourceBlockIds. Never diagnose mood from events or invent
                  entities, and never write long-term memory directly.
                - Multi-version requests return six review-only
                  suggest_version operations: concise, gentle, moments,
                  wechat, english and bilingual. Do not return original; the
                  editor shows the unchanged source as an original read-only
                  version. Each text is independent Markdown without HTML/CSS,
                  preserves facts and numbers, avoids invented details and
                  formulaic language, and never mutates the source post.
                - Typed summary candidates are source-grounded: three_line has
                  exactly three lines, key_points has 3-5 items,
                  original_sentence must quote a cited block verbatim, and every
                  typed summary needs real sourceBlockIds from the snapshot.
                - If the post already has an H1, rewrite that H1 instead of
                  inserting another title. AI drafts replace only empty posts.
                - Steps require 1-20 short items. Photo Pair can only apply
                  to an existing two-image gallery; never invent media.
                - For element extraction, return 1-4 useful insert_component
                  operations, never all types by default. Every element needs
                  1-4 real sourceBlockIds and may only reorganize facts written
                  there. timeline/route/dialogue/checklist/budget/steps use
                  items; before-after needs exactly two items; warning/tip/
                  highlight/closing use text; fold and word-card use two lines
                  in text (short title/word, newline, body/meaning). Never
                  invent dialogue, prices, places, tasks or definitions.
                - Lead, Highlight, Tip and Closing are editable paragraphs.
                  Inserting one requires text; replacing one may keep its text.
                - If the target is ambiguous, return an error field asking
                  one short clarification question.
                - Reply in the JSON schema:
                  {"version":1,"scope":"document|block|selection",
                  "summary":"...","operations":[...]}
            """.trimIndent()
            val user = """
                Current post snapshot:
                ${snapshot.toString()}

                Instruction:
                ${command.trim()}
            """.trimIndent()
            return JSONObject()
                .put("model", "deepseek-chat")
                .put("stream", false)
                .put("temperature", 0.15)
                .put("max_tokens", 4_096)
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "system")
                                .put("content", system),
                        )
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", user),
                        ),
                )
        }

        fun buildLayoutRequest(structure: JSONObject): JSONObject {
            val system = """
                You are Xiaoying's journal art director.
                Choose one safe layout from the provided finite options.
                Return JSON only. Never return HTML, CSS, Markdown, prose or
                instructions. Do not alter or request note text.

                Return exactly:
                {
                  "packId":"white-tea|morning-mist|rose-paper|ink-garden|photo-story|quiet-night",
                  "density":"airy|balanced|compact",
                  "emphasis":"balanced|heading-led|quote-led|image-led",
                  "imageEmphasis":"balanced|contained|immersive"
                }
            """.trimIndent()
            val user = """
                Structural statistics:
                ${structure.toString()}
            """.trimIndent()
            return JSONObject()
                .put("model", "deepseek-chat")
                .put("stream", false)
                .put("temperature", 0)
                .put("max_tokens", 300)
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "system")
                                .put("content", system),
                        )
                        .put(
                            JSONObject()
                                .put("role", "user")
                                .put("content", user),
                        ),
                )
        }

        fun parseLayoutPlan(content: String): JSONObject {
            val clean = content.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = clean.indexOf('{')
            val end = clean.lastIndexOf('}')
            require(start >= 0 && end > start) {
                "AI returned no layout plan"
            }
            val plan = runCatching {
                JSONObject(clean.substring(start, end + 1))
            }.getOrElse {
                throw IllegalArgumentException(
                    "AI returned invalid layout JSON",
                )
            }
            require(plan.length() == 4) {
                "AI returned unexpected layout fields"
            }
            require(LAYOUT_PACKS.contains(plan.optString("packId"))) {
                "AI returned an unknown pack"
            }
            require(
                plan.optString("density") in LAYOUT_DENSITIES,
            ) {
                "AI returned an invalid density"
            }
            require(
                plan.optString("emphasis") in LAYOUT_EMPHASES,
            ) {
                "AI returned an invalid emphasis"
            }
            require(
                plan.optString("imageEmphasis") in
                    LAYOUT_IMAGE_EMPHASES,
            ) {
                "AI returned an invalid image emphasis"
            }
            return plan
        }

        fun parsePlan(content: String): JSONObject {
            var clean = content.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = clean.indexOf('{')
            val end = clean.lastIndexOf('}')
            require(start >= 0 && end > start) {
                "AI returned no edit plan"
            }
            clean = clean.substring(start, end + 1)
            val plan = runCatching { JSONObject(clean) }.getOrElse {
                throw IllegalArgumentException(
                    "AI returned invalid edit-plan JSON",
                )
            }
            require(plan.optInt("version") == 1) {
                "AI returned an unsupported edit-plan version"
            }
            val operations = plan.optJSONArray("operations")
            require(operations != null && operations.length() > 0) {
                "AI returned no edit operations"
            }
            require(operations.length() <= 24) {
                "AI returned too many edit operations"
            }
            return plan
        }

        fun directRequester(
            apiKey: String,
            baseUrl: String = DEFAULT_BASE_URL,
            model: String = DEFAULT_MODEL,
            protocol: JournalModelProtocol =
                JournalModelProtocol.OPENAI_CHAT,
            capabilities: Set<JournalModelCapability> = setOf(
                JournalModelCapability.STRUCTURED_OUTPUT,
                JournalModelCapability.TOOL_CALLING,
            ),
            maxOutput: Int = 4_096,
        ): (JSONObject) -> String {
            val endpoint = OnlineAiEndpoint(
                profileId = "direct",
                provider = "direct",
                label = model,
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model,
                capabilities = capabilities,
                protocol = protocol,
                contextLength = 32_768,
                maxOutput = maxOutput,
            )
            val client = YingModelApiClient()
            return { payload ->
                val messages = payload.optJSONArray("messages")
                    ?: throw IOException("AI request messages are missing.")
                client.request(
                    endpoint = endpoint,
                    messages = messages,
                    maxTokens = payload.optInt("max_tokens", maxOutput),
                    temperature = payload.optDouble("temperature", 0.15),
                ).content
            }
        }

        private val LAYOUT_PACKS = setOf(
            "white-tea",
            "morning-mist",
            "rose-paper",
            "ink-garden",
            "photo-story",
            "quiet-night",
        )
        private val LAYOUT_DENSITIES = setOf(
            "airy",
            "balanced",
            "compact",
        )
        private val LAYOUT_EMPHASES = setOf(
            "balanced",
            "heading-led",
            "quote-led",
            "image-led",
        )
        private val LAYOUT_IMAGE_EMPHASES = setOf(
            "balanced",
            "contained",
            "immersive",
        )
    }
}
