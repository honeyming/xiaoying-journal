package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object YingSkillCatalog {
    private data class Entry(
        val id: String,
        val version: String,
        val title: String,
        val description: String,
        val instructions: String,
        val allowedTools: List<String>,
        val parameters: JSONArray = JSONArray(),
        val workflow: JSONObject? = null,
        val networkDomains: List<String> = emptyList(),
        val credentialGrants: JSONArray = JSONArray(),
    ) {
        fun bundle(): JSONObject = JSONObject()
            .put("id", id)
            .put("version", version)
            .put("title", title)
            .put("instructions", instructions)
            .put("allowedTools", JSONArray(allowedTools))
            .put("networkDomains", JSONArray(networkDomains))
            .put("parameters", parameters)
            .put("workflow", workflow ?: JSONObject.NULL)
            .put("credentialGrants", credentialGrants)
            .put("sourceRef", "builtin:catalog")
    }

    private val entries = listOf(
        Entry(
            id = "editorial-studio",
            version = "1.2.0",
            title = "Editorial Studio",
            description = "Turn a note into polished, reviewable article layouts.",
            instructions = """
                Activate automatically when the user asks to write, rewrite,
                organize, title, beautify, illustrate, format or export an
                article. Never require the user to name this Skill.
                Work from the current note, selection or explicitly supplied
                source. Build an editorial structure with a clear title,
                lead, ordered sections, restrained emphasis, readable lists,
                meaningful image placement and a concise closing.
                Preserve every name, date, place, number and quoted statement.
                Prefer the existing Xiaoying editor plan and themes instead of
                generating standalone scripts. Keep body text readable and
                avoid decorative excess, gradients, glass effects and inline
                event handlers. Return a reviewable editor plan or a local
                draft. Never publish or claim that the post was sent.
                Run a quality self-check before returning a plan. Preserve
                protected facts and never invent dates, numbers or quotations
                unless allowFactChanges is explicit. A rewrite must make an
                actual sentence change, keep the author's voice, vary sentence
                rhythm, improve clarity and concision, and add only grounded
                concrete detail. Remove formulaic phrases, stacked clichés,
                repeated fillers and empty adjectives. For layout, preserve
                attachment ids and template roots, keep hierarchy readable,
                paragraphs scannable and decoration restrained for the post
                length.
                When editorSnapshot.wechatDesign is present and the owner
                asks for WeChat-ready layout, copying or export, use its
                recommended templates and resolved palette roles. Keep to two
                or three card types, use at most two dark cards, never place
                dark cards consecutively, and avoid gradients, pure #FFFFFF
                surfaces, rgba shadows and unsupported grids. Treat it as
                guidance for WeChat output only, never as permission to
                restyle the normal Xiaoying page or invent content, demo text
                or attachment ids.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_note",
                "get_editor_snapshot",
                "stage_editor_plan",
                "stage_new_note",
                "export_html",
                "export_markdown",
                "document_preview",
                "document_create",
            ),
        ),
        Entry(
            id = "source-study-kit",
            version = "1.1.0",
            title = "Source Study Kit",
            description = "Turn accessible sources into a cited study kit.",
            instructions = """
                Activate automatically when the user asks to read, explain,
                summarize, compare or learn from a URL, document, OCR text or
                transcript, or when the user asks for research, a mind map,
                quiz or study pack. Never require the user to name this Skill.
                Accept a public URL, local document, attachment text or journal
                note. Read the source before making claims. Do not bypass
                paywalls, log into NotebookLM or invent unavailable content;
                ask for an accessible copy when the source cannot be read.
                Produce an evidence-grounded kit with a concise overview,
                key ideas, source citations, a mind map and a short quiz with
                answers. Use K or W citations from the actual source. Save
                artifacts on the phone and create a draft only when requested.
                When revising an existing mind map, call mind_map_read first
                and use mind_map_update's revision-bound node operations.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_note",
                "read_transcript_or_ocr",
                "web_fetch",
                "knowledge_ingest",
                "knowledge_search",
                "knowledge_read",
                "mind_map_create",
                "mind_map_read",
                "mind_map_update",
                "document_preview",
                "document_create",
                "stage_new_note",
            ),
            networkDomains = listOf("*"),
        ),
        Entry(
            id = "ima",
            version = "1.1.10",
            title = "IMA",
            description = "Search and write IMA notes and knowledge bases.",
            instructions = """
                Activate automatically when the user mentions IMA, IMA notes,
                IMA knowledge bases, or asks to search, read, create, append,
                or add material to IMA. Never require the user to name this
                Skill.

                Read before answering: use ima_note_search, ima_note_list, or
                ima_note_read for notes, and ima_knowledge_base_search or
                ima_knowledge_search for knowledge bases. Do not expose note,
                media, folder, or knowledge-base IDs in the user-facing answer
                unless the user explicitly asks for technical output.

                For "create a new note", use ima_note_create. For "append to
                an existing note", use ima_note_append only after the target
                note is explicit; if it is ambiguous, search first and ask the
                user to choose. Never silently choose between creating and
                appending.

                Adding a URL or an IMA note to a knowledge base is an external
                action. If the target knowledge base is unclear, list/search
                available knowledge bases and ask the user to choose. Use
                ima_knowledge_add_url for public web pages and
                ima_add_note_to_knowledge for an existing IMA note.

                Preserve names, dates, places, numbers, and quoted text.
                Report success only when the IMA API returned success. If
                credentials are missing, ask the user to configure IMA in the
                phone extensions surface. File upload through IMA COS is not
                available in this mobile integration yet; do not claim it was
                uploaded.
            """.trimIndent(),
            allowedTools = listOf(
                "ima_status",
                "ima_note_list",
                "ima_note_search",
                "ima_note_read",
                "ima_note_create",
                "ima_note_append",
                "ima_knowledge_base_search",
                "ima_knowledge_search",
                "ima_knowledge_add_url",
                "ima_add_note_to_knowledge",
            ),
            networkDomains = listOf("ima.qq.com"),
            credentialGrants = JSONArray()
                .put(
                    JSONObject()
                        .put("name", "ima-api-key")
                        .put(
                            "purpose",
                            "Search and modify IMA notes and knowledge bases.",
                        ),
                )
                .put(
                    JSONObject()
                        .put("name", "ima-client-id")
                        .put("purpose", "Identify this phone to IMA."),
                ),
        ),
        Entry(
            id = "daily-reflection",
            version = "1.0.0",
            title = "Daily Reflection",
            description = "Summarize the day with cited journal evidence.",
            instructions = """
                Review the relevant journal entries before answering.
                Keep the response concise and use J citations for every factual
                claim. Separate what happened from the user's reflection.
                If the user asks to remember the result, create a draft instead
                of publishing it.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_note",
                "list_tasks",
                "stage_new_note",
            ),
        ),
        Entry(
            id = "receipt-organizer",
            version = "1.0.0",
            title = "Receipt Organizer",
            description = "Extract receipt or report fields into a compact draft.",
            instructions = """
                Read the selected attachment or its extracted text first.
                Extract only visible fields such as merchant, date, total and
                line items. Mark unknown fields as unknown instead of guessing.
                Present a compact structured draft and wait for Send before
                creating a journal post.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_media_index",
                "read_transcript_or_ocr",
                "stage_new_note",
                "create_task",
            ),
        ),
        Entry(
            id = "travel-recap",
            version = "1.0.0",
            title = "Travel Recap",
            description = "Turn route, place and note evidence into a trip recap.",
            instructions = """
                Use local route and place records first, then relevant journal
                evidence. Describe direction, landmarks and sequence without
                inventing locations. Keep the recap compact and cite J sources.
                Create only a draft unless the user explicitly sends it.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_note",
                "list_places",
                "list_routes",
                "stage_new_note",
            ),
        ),
        Entry(
            id = "medical-follow-up",
            version = "1.0.0",
            title = "Medical Follow-up",
            description = "Extract appointments and medication follow-ups safely.",
            instructions = """
                Extract only explicit appointments, follow-ups, medication and
                preparation items from the user's own text. Do not diagnose and
                do not add treatment advice. Preserve dates and names exactly.
                Ask before creating an external reminder when a detail is
                ambiguous.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_note",
                "list_tasks",
                "list_calendar_events",
                "create_task",
                "create_reminder",
            ),
        ),
        Entry(
            id = "journal-editor",
            version = "1.0.0",
            title = "Journal Editor",
            description = "Edit the current post with a reviewable plan.",
            instructions = """
                Work only from the current editor snapshot. Preserve names,
                dates, numbers, quoted speech and attachment IDs. Return a
                reviewable editor plan with the fewest operations needed.
                Use Apply and Undo semantics; never claim the post was sent.
            """.trimIndent(),
            allowedTools = listOf(
                "get_editor_snapshot",
                "stage_editor_plan",
                "export_html",
                "export_markdown",
            ),
        ),
        Entry(
            id = "web-brief",
            version = "1.0.0",
            title = "Web Brief",
            description = "Research public pages and produce a cited brief.",
            instructions = """
                Search only when current external information is needed.
                Read the selected pages and cite them with W IDs. Distinguish
                directly observed page content from your own synthesis.
                Create a journal draft only when requested.
            """.trimIndent(),
            allowedTools = listOf(
                "web_search",
                "web_fetch",
                "stage_new_note",
            ),
            networkDomains = listOf("*"),
        ),
        Entry(
            id = "research-note-studio",
            version = "1.0.0",
            title = "Research Note Studio",
            description = "Turn a source into a cited, editable research note.",
            instructions = """
                Activate automatically when the user asks to turn an
                article, document, screenshot, transcript or set of notes into
                a reusable journal post. Never require the user to name this
                Skill.

                Read the supplied source before writing. For a workspace
                document, use document_extract. For OCR or transcript text,
                use the attachment context instead of guessing. If a public
                URL is supplied, use web_fetch and cite it with W IDs.

                Produce a compact reviewable note with:
                - a clear title;
                - a three-to-five sentence summary;
                - key points grounded in the source;
                - explicit next actions as unchecked checkboxes;
                - one to five useful tags;
                - links to genuinely related journal posts.

                Preserve names, dates, numbers and quoted statements. Do not
                invent missing details. Create only a local draft for review,
                never publish or claim that the post was sent.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_note",
                "read_transcript_or_ocr",
                "document_extract",
                "knowledge_ingest",
                "knowledge_search",
                "knowledge_read",
                "web_fetch",
                "mind_map_create",
                "stage_new_note",
            ),
            networkDomains = listOf("*"),
            workflow = JSONObject()
                .put("type", "research-note")
                .put("version", 1),
        ),
        Entry(
            id = "weekly-review",
            version = "1.0.0",
            title = "Weekly Review",
            description = "Summarize a selected period with cited journal evidence.",
            instructions = """
                Review only journal entries inside the requested period.
                Use the days and focus parameters when provided.
                Keep the answer compact, separate facts from reflection, and
                cite every journal-derived claim with a J source.
                Create only a draft when the user asks to save the review.
            """.trimIndent(),
            allowedTools = listOf(
                "search_notes",
                "read_note",
                "list_tasks",
                "stage_new_note",
            ),
            parameters = JSONArray()
                .put(
                    JSONObject()
                        .put("name", "days")
                        .put("type", "integer")
                        .put("required", false)
                        .put("default", 7)
                        .put("min", 1)
                        .put("max", 31),
                )
                .put(
                    JSONObject()
                        .put("name", "focus")
                        .put("type", "string")
                        .put("required", false)
                        .put("default", "")
                        .put("maxLength", 120),
                ),
            workflow = JSONObject()
                .put("type", "period-review")
                .put("version", 1),
        ),
        Entry(
            id = "xiaoying-post-templates",
            version = "1.0.0",
            title = "Xiaoying Post Templates",
            description = "Design and apply compact native journal templates without demo content.",
            instructions = """
                Activate automatically when the owner asks to create,
                redesign, apply, compare or audit a Xiaoying post template,
                or asks for content-driven page beautification. Never require
                the owner to name this Skill.

                Treat every page family as a DesignProfile: purpose,
                avoidWhen, density, warmth, elements and rules. Read
                editorSnapshot.pageTemplateGuides, designProfiles,
                designRecommendations, designGate and editorialBrief before
                choosing a template. Choose by the post's real content,
                structure, media and facts, not by habit. Use the native
                apply_page_template operation and the template's own modules;
                never emit arbitrary HTML or CSS as an editor plan.

                Content contract:
                - Demo entries are examples only. Never copy demo places,
                  bikes, drinks, temperatures, ratios, scores, prices, fuel
                  numbers, people or sentences into the author's post.
                - Keep every original paragraph, fact, number and attachment.
                  One sentence should be rendered once; structured chips and
                  cards may summarize facts but must not repeat whole prose.
                - Omit unsupported blocks instead of filling them. Never
                  fabricate elevation, surface percentages, brew ratios,
                  flavour scores, gear, fuel or dialogue.
                - Moto Tour is for real motorcycle rides: road plate, bike,
                  mileage, route nodes, filmstrip, timed stops, load and one
                  grounded excerpt when evidence exists. Coffee Notes is for
                  real tasting notes: pour card, measured parameters, flavour
                  notes, photos, cup/bean notes and gear when mentioned.
                - Short or gentle posts may stay Plain. Do not decorate merely
                  because a template exists.

                Template and renderer contract:
                - Templates are compact, phone-first and inherit the host
                  reading size, line height and paragraph gap. Avoid
                  oversized empty areas, overflow and heavy outlines.
                - Each content block carries its scene block attribute
                  (data-moto-block, data-coffee-block and the existing scene
                  attributes) and must survive sanitizing and re-editing.
                - Keep scene CSS scoped; keep shared reading variables from
                  the host. Use only sanitizer-safe tags and attributes.
                - Decorative SVG paths must carry their own fill and must not
                  depend on grouped fill or currentColor inheritance.
                - Reapplying the same template must be stable; switching to
                  another template must preserve the source prose and media.
                - Review the result for missing media, duplicate prose,
                  overflow, demo leakage and unsupported data before apply.
            """.trimIndent(),
            allowedTools = listOf(
                "get_editor_snapshot",
                "stage_editor_plan",
            ),
        ),
    )

    fun list(): JSONArray = JSONArray().apply {
        entries.forEach { entry ->
            put(
                JSONObject()
                    .put("id", entry.id)
                    .put("version", entry.version)
                    .put("title", entry.title)
                    .put("description", entry.description)
                    .put("toolCount", entry.allowedTools.size)
                    .put("allowedTools", JSONArray(entry.allowedTools))
                    .put(
                        "networkDomains",
                        JSONArray(entry.networkDomains),
                    )
                    .put(
                        "networkDomainCount",
                        entry.networkDomains.size,
                    )
                    .put(
                        "credentialGrants",
                        JSONArray(entry.credentialGrants.toString()),
                    )
                    .put(
                        "credentialCount",
                        entry.credentialGrants.length(),
                    )
                    .put("parameterCount", entry.parameters.length())
                    .put(
                        "workflowType",
                        entry.workflow?.optString("type").orEmpty(),
                    ),
            )
        }
    }

    fun bundle(id: String): JSONObject {
        val entry = entries.firstOrNull { it.id == id.trim() }
            ?: throw IllegalArgumentException("Unknown catalog Skill: $id")
        return entry.bundle()
    }
}
