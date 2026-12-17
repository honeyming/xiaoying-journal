package com.xiaoying.journal

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

class YingDocumentTools(
    private val workspace: YingWorkspaceStore,
    private val pdfWriter: ((YingSemanticDocument) -> ByteArray)? = null,
    private val mutationTools: YingWorkspaceTools? = null,
    private val extractor: YingDocumentExtractor = YingDocumentExtractor(),
    imageLoader: ((String) -> YingDocumentImage?)? = null,
) {
    private val structured = YingStructuredDocumentEngine(workspace)
    private val renderers = YingSemanticDocumentRenderers(
        workspace,
        imageLoader,
    )

    fun executeUndoable(validated: YingValidatedToolCall): JSONObject {
        val mutationExecutor = mutationTools ?: return execute(validated)
        val effective = if (
            validated.call.tool == "document_create" &&
            validated.call.arguments.optString("path").isBlank()
        ) {
            val format = validated.call.arguments
                .optString("format")
                .trim()
                .lowercase()
            require(format in DOCUMENT_FORMATS) {
                "Unsupported document format."
            }
            val arguments = JSONObject(validated.call.arguments.toString())
                .put("path", defaultDocumentPath(format))
            YingValidatedToolCall(
                validated.call.copy(arguments = arguments),
                validated.effect,
            )
        } else {
            validated
        }
        return mutationExecutor.executeFileMutation(
            mutationTargets(effective),
        ) {
            execute(effective)
        }
    }

    fun execute(validated: YingValidatedToolCall): JSONObject =
        when (validated.call.tool) {
            "document_preview" -> preview(validated.call.arguments)
            "document_extract" -> extract(validated.call.arguments)
            "document_create" -> create(validated.call.arguments)
            else -> structured.execute(validated)
        }

    private fun preview(args: JSONObject): JSONObject {
        val model = parse(args)
        val catalog = YingDocumentTemplateCatalog.previewJson()
        return model.toJson()
            .put("availableTemplates", catalog.getJSONArray("templates"))
            .put("availableStyles", catalog.getJSONArray("styles"))
            .put("formats", JSONArray(DOCUMENT_FORMATS))
            .put("sourcePath", args.optString("sourcePath").trim())
            .put("previewOnly", true)
    }

    private fun extract(args: JSONObject): JSONObject {
        val path = args.optString("path").trim()
        require(path.isNotBlank()) { "Workspace path is required." }
        return extractor.extract(
            file = workspace.canonicalFile(path),
            mimeType = args.optString("mimeType"),
            maxChars = args.optInt(
                "maxChars",
                YingDocumentExtractor.MAX_TEXT_CHARS,
            ),
        ).toJson().put("path", path)
    }

    private fun create(args: JSONObject): JSONObject {
        val format = args.optString("format").trim().lowercase()
        require(format in DOCUMENT_FORMATS) {
            "Unsupported document format."
        }
        val model = parse(args)
        val requested = args.optString("path").trim().ifBlank {
            defaultDocumentPath(format)
        }
        val path = if (requested.contains('.')) {
            requested
        } else {
            "$requested.$format"
        }
        require(path.endsWith(".$format", ignoreCase = true)) {
            "Document path extension must match $format."
        }
        val bytes = when (format) {
            "docx" -> renderers.docx(model)
            "xlsx" -> renderers.xlsx(model)
            "pptx" -> renderers.pptx(model)
            "pdf" -> pdfWriter?.invoke(model)
                ?: throw IllegalStateException(
                    "PDF generation is unavailable.",
                )
            else -> error("Unsupported format")
        }
        val file = workspace.writeBytes(path, bytes)
        return JSONObject()
            .put("path", file.optString("path"))
            .put("format", format)
            .put("title", model.title)
            .put("template", model.template)
            .put("style", model.style)
            .put("sourcePath", args.optString("sourcePath").trim())
            .put("blockCount", model.blocks.size)
            .put("previewOnly", false)
            .put("file", file)
    }

    private fun parse(args: JSONObject): YingSemanticDocument {
        val sourcePath = args.optString("sourcePath").trim()
        val body = if (sourcePath.isNotBlank()) {
            workspace.readText(sourcePath)
        } else {
            args.optString("body")
        }
        return YingSemanticDocumentParser.parse(
            title = args.optString("title"),
            body = body,
            template = args.optString("template", "note"),
            style = args.optString("style", "editorial"),
        )
    }

    private fun defaultDocumentPath(format: String): String =
        "documents/ying-" +
            LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"),
            ) +
            ".$format"

    companion object {
        val TOOL_NAMES = setOf(
            "document_preview",
            "document_extract",
            "document_create",
            "spreadsheet_read",
            "spreadsheet_update",
            "spreadsheet_report",
            "mind_map_create",
            "mind_map_read",
            "mind_map_update",
        )
        private val DOCUMENT_FORMATS = setOf(
            "pdf",
            "docx",
            "pptx",
            "xlsx",
        )

        fun mutationTargets(validated: YingValidatedToolCall): List<String> {
            if (validated.call.tool != "document_create") {
                return when (validated.call.tool) {
                    "spreadsheet_update" -> listOf(
                        validated.call.arguments.optString("path").trim(),
                    ).filter(String::isNotBlank)
                    "spreadsheet_report" -> listOf(
                        validated.call.arguments.optString("pathOut").trim(),
                    ).filter(String::isNotBlank)
                    "mind_map_create", "mind_map_update" ->
                        mindMapTargets(validated.call.arguments)
                    else -> emptyList()
                }
            }
            val args = validated.call.arguments
            val format = args.optString("format").trim().lowercase()
            val requested = args.optString("path").trim()
            return if (requested.isBlank() || format.isBlank()) {
                emptyList()
            } else if (requested.contains('.')) {
                listOf(requested)
            } else {
                listOf("$requested.$format")
            }
        }

        private fun mindMapTargets(arguments: JSONObject): List<String> {
            val base = runCatching {
                YingMindMapDocument.basePath(
                    arguments.optString("path"),
                    arguments.optString("title"),
                )
            }.getOrNull()?.takeIf(String::isNotBlank) ?: return emptyList()
            return listOf(
                "$base.map.json",
                "$base.md",
                "$base.html",
            )
        }
    }
}
