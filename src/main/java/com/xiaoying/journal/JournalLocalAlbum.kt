package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

object JournalLocalAlbum {
    private const val MAX_ALBUM_IMAGE_BYTES = 30L * 1024 * 1024

    fun create(
        timeline: JSONObject,
        startDate: String,
        endDate: String,
        title: String,
        entryIds: Set<String>,
        targetDirectory: File,
    ): File {
        val items = timeline.optJSONArray("items") ?: JSONArray()
        val selected = buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val date = item.optString("local_date")
                val matchesSelection = if (entryIds.isNotEmpty()) {
                    id in entryIds
                } else {
                    date >= startDate && date <= endDate
                }
                if (matchesSelection) add(JSONObject(item.toString()))
            }
        }.sortedBy {
            it.optString("created_at_utc")
        }
        require(selected.isNotEmpty()) { "No journal entries matched this memory." }

        val albumTitle = title.trim().ifBlank { "小樱纪念册" }
        val dates = selected.map { it.optString("local_date") }
            .filter(String::isNotBlank)
            .sorted()
        val firstDate = dates.firstOrNull() ?: startDate
        val lastDate = dates.lastOrNull() ?: endDate
        val html = render(
            albumTitle,
            firstDate,
            lastDate,
            selected,
            File(targetDirectory, "media").apply { mkdirs() },
        )
        targetDirectory.mkdirs()
        val signature = MessageDigest.getInstance("SHA-256")
            .digest(
                (
                    "$albumTitle|$firstDate|$lastDate|" +
                        selected.joinToString("|") {
                            it.optString("id")
                        }
                    ).toByteArray(Charsets.UTF_8),
            )
            .joinToString("") { "%02x".format(it) }
            .take(10)
        val target = File(
            targetDirectory,
            "xiaoying-memory-$firstDate-$lastDate-$signature.html",
        )
        val temporary = File(target.parentFile, target.name + ".part")
        FileOutputStream(temporary).use {
            it.write(html.toByteArray(Charsets.UTF_8))
        }
        if (target.exists()) target.delete()
        check(temporary.renameTo(target)) {
            "Could not save the memory album."
        }
        return target
    }

    private fun render(
        title: String,
        firstDate: String,
        lastDate: String,
        entries: List<JSONObject>,
        mediaDirectory: File,
    ): String {
        val generated = SimpleDateFormat(
            "yyyy.MM.dd",
            Locale.US,
        ).format(Date())
        val body = StringBuilder()
        var currentDate = ""
        entries.forEach { entry ->
            val date = entry.optString("local_date")
            if (date.isNotBlank() && date != currentDate) {
                if (currentDate.isNotBlank()) body.append("</section>")
                body.append(
                    "<section class=\"day\"><h2>${escape(date)}</h2>",
                )
                currentDate = date
            }
            val text = entry.optString("body")
                .ifBlank { entry.optString("transcript") }
                .replace(
                    Regex("""!\[[^\]]*]\([^)]*\)"""),
                    "",
                )
                .trim()
            val time = formatTime(entry.optString("created_at_utc"))
            body.append("<article class=\"note\">")
            body.append(
                "<div class=\"note-meta\"><span>${escape(time)}</span>" +
                    "<span>${escape(sourceLabel(entry))}</span></div>",
            )
            if (text.isNotBlank()) {
                body.append(
                    "<div class=\"copy\">${escape(text).replace("\n", "<br>")}</div>",
                )
            }
            val place = entry.optString("place_name")
            if (place.isNotBlank()) {
                body.append(
                    "<div class=\"place\">⌖ ${escape(place)}</div>",
                )
            }
            val tags = entry.optJSONArray("tags")
            if (tags != null && tags.length() > 0) {
                body.append("<div class=\"tags\">")
                for (index in 0 until tags.length()) {
                    body.append("<span>#${escape(tags.optString(index))}</span>")
                }
                body.append("</div>")
            }
            val imageSources = linkedMapOf<String, String>()
            val attachments = entry.optJSONArray("attachments")
            val files = mutableListOf<String>()
            if (attachments != null) {
                for (index in 0 until attachments.length()) {
                    val attachment = attachments.optJSONObject(index) ?: continue
                    val mime = attachment.optString("mime_type")
                    if (mime.startsWith("image/")) {
                        val path = attachment.optString("local_path")
                            .ifBlank { attachment.optString("cached_path") }
                        if (path.isNotBlank()) {
                            imageSources[path] = mime
                        }
                    } else {
                        val name = attachment.optString("file_name").trim()
                        if (name.isNotBlank()) files += name
                    }
                }
            }
            val bodyHtml = entry.optString("body_html")
            if (bodyHtml.isNotBlank()) {
                val imagePattern = Regex(
                    """(?is)<img\b[^>]*\bsrc\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s>]+))""",
                )
                imagePattern.findAll(bodyHtml).forEach { match ->
                    val source = match.groupValues
                        .drop(1)
                        .firstOrNull(String::isNotBlank)
                        .orEmpty()
                    val path = localImagePath(source)
                    if (path.isNotBlank()) {
                        imageSources.putIfAbsent(path, "image/jpeg")
                    }
                }
            }
            val images = imageSources.mapNotNull { (path, mime) ->
                albumImageReferenceFromPath(
                    path,
                    mime,
                    mediaDirectory,
                )
            }
            if (images.isNotEmpty()) {
                body.append(
                    "<div class=\"gallery\" data-memory-gallery>",
                )
                body.append("<div class=\"gallery-track\">")
                images.forEachIndexed { index, image ->
                    body.append(
                        "<button class=\"image\" type=\"button\" " +
                            "data-preview=\"true\" " +
                            "aria-label=\"Image ${index + 1} of " +
                            "${images.size}\">" +
                            "<img src=\"${escape(image)}\" alt=\"\">" +
                            "<span class=\"gallery-page\">" +
                            "${index + 1}/${images.size}</span></button>",
                    )
                }
                body.append("</div>")
                body.append("</div>")
            }
            if (files.isNotEmpty()) {
                body.append(
                    "<div class=\"files\">" +
                        files.distinct().joinToString("") {
                            "<span>${escape(it)}</span>"
                        } +
                        "</div>",
                )
            }
            body.append("</article>")
        }
        if (currentDate.isNotBlank()) body.append("</section>")
        val range = if (firstDate == lastDate) {
            firstDate
        } else {
            "$firstDate — $lastDate"
        }
        return """
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>${escape(title)}</title>
<style>
:root{color-scheme:light;--ink:#2b2422;--muted:#756865;--paper:#fffaf8;--bg:#f5efec;--accent:#a94464;--soft:#f7e5eb}
*{box-sizing:border-box}
html,body{margin:0;min-height:100%;background:var(--bg);color:var(--ink)}
body{font-family:"Source Han Sans SC","Noto Sans CJK SC","Microsoft YaHei UI",sans-serif;-webkit-font-smoothing:antialiased}
.shell{width:min(100%,760px);margin:0 auto;padding:24px 16px 44px}
.album-head{padding:8px 2px 20px}
h1{margin:0;font-size:clamp(22px,7vw,32px);line-height:1.2;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.meta{margin-top:7px;color:var(--muted);font-size:12px}
.day{margin-top:14px}.day h2{margin:0 0 8px;color:var(--accent);font-size:13px;letter-spacing:.04em}
.note{--note-pad:15px;margin:0 0 9px;padding:14px var(--note-pad);border-radius:15px;background:var(--paper);box-shadow:0 5px 18px rgba(73,44,54,.06)}
.note-meta{display:flex;justify-content:space-between;gap:12px;color:var(--muted);font-size:11px}
.copy{margin-top:8px;font-size:15px;line-height:1.72;overflow-wrap:anywhere}
.place{margin-top:8px;color:var(--accent);font-size:12px}.tags{display:flex;flex-wrap:wrap;gap:5px;margin-top:9px}
.tags span,.files span{padding:3px 7px;border-radius:999px;background:var(--soft);color:#7a3e52;font-size:11px}
.gallery{position:relative;width:100%;margin:10px 0 0;overflow:hidden;border-radius:12px;background:transparent;clip-path:inset(0 round 12px)}
.gallery-track{display:flex;width:100%;overflow-x:auto;overflow-y:hidden;scroll-snap-type:x mandatory;scrollbar-width:none;-webkit-overflow-scrolling:touch;overscroll-behavior-x:contain}
.gallery-track::-webkit-scrollbar{display:none}
.image{position:relative;display:block;flex:0 0 100%;width:100%;min-width:0;aspect-ratio:4/3;padding:0;border:0;overflow:hidden;background:transparent;scroll-snap-align:start;scroll-snap-stop:always}
.image img{display:block;width:100%;height:100%;margin:0;object-fit:cover;object-position:center}
.gallery-page{position:absolute;right:9px;bottom:9px;padding:3px 7px;border-radius:999px;background:rgba(22,18,17,.72);color:#fff;font-size:10px;font-weight:600;line-height:1;text-align:center;font-variant-numeric:tabular-nums;pointer-events:none;user-select:none}
.files{display:flex;flex-wrap:wrap;gap:5px;margin-top:9px}
.preview{position:fixed;z-index:20;inset:0;display:none;place-items:center;padding:14px;background:rgba(10,8,8,.92)}
.preview.open{display:grid}.preview img{max-width:100%;max-height:100%;object-fit:contain}
@media(max-width:380px){.shell{padding-left:12px;padding-right:12px}.note{--note-pad:13px;padding:13px var(--note-pad)}.copy{font-size:14px}}
</style>
</head>
<body>
<main class="shell">
<header class="album-head">
<h1>${escape(title)}</h1>
<div class="meta">${escape(range)} · ${entries.size} 篇 · 生成于 ${escape(generated)}</div>
</header>
$body
</main>
<div class="preview" id="preview" role="dialog" aria-label="查看图片"><img alt=""></div>
<script>
document.querySelectorAll("[data-memory-gallery]").forEach(function(gallery){
  var track=gallery.querySelector(".gallery-track");
  if(!track)return;
  track.scrollLeft=0;
  requestAnimationFrame(function(){track.scrollLeft=0;});
});
document.addEventListener("click",function(event){
  var button=event.target.closest("[data-preview]");
  if(button){
    var preview=document.getElementById("preview");
    var image=button.querySelector("img");
    if(image){
      preview.querySelector("img").src=image.getAttribute("src");
      preview.classList.add("open");
    }
    return;
  }
  if(event.target.closest("#preview")){
    document.getElementById("preview").classList.remove("open");
  }
});
</script>
</body>
</html>
        """.trimIndent()
    }

    private fun albumImageReferenceFromPath(
        path: String,
        mime: String,
        mediaDirectory: File,
    ): String? {
        if (path.isBlank()) return null
        val file = File(path)
        if (
            !file.isFile ||
            file.length() <= 0L ||
            file.length() > MAX_ALBUM_IMAGE_BYTES
        ) {
            return null
        }
        val key = MessageDigest.getInstance("SHA-256")
            .digest(file.canonicalPath.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(20)
        val extension = file.extension
            .lowercase(Locale.US)
            .takeIf { it.matches(Regex("[a-z0-9]{1,5}")) }
            ?: imageExtension(mime)
        val target = File(mediaDirectory, "$key.$extension")
        if (!target.isFile || target.length() != file.length()) {
            val temporary = File(mediaDirectory, target.name + ".part")
            file.inputStream().use { input ->
                FileOutputStream(temporary).use { output ->
                    input.copyTo(output)
                }
            }
            if (target.exists()) target.delete()
            check(temporary.renameTo(target)) {
                "Could not save a memory image."
            }
        }
        return "media/${target.name}"
    }

    private fun localImagePath(source: String): String {
        val clean = source.trim()
        if (clean.startsWith("/")) return clean
        if (!clean.startsWith("file:")) return ""
        return runCatching {
            java.net.URI(clean).path
        }.getOrNull().orEmpty()
    }

    private fun imageExtension(mime: String): String = when (mime) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/heic", "image/heif" -> "heic"
        "image/avif" -> "avif"
        else -> "jpg"
    }

    private fun formatTime(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val instant = java.time.Instant.parse(raw)
            java.time.format.DateTimeFormatter
                .ofPattern("HH:mm")
                .withZone(java.time.ZoneId.of("Asia/Shanghai"))
                .format(instant)
        }.getOrDefault("")
    }

    private fun sourceLabel(entry: JSONObject): String =
        when (entry.optString("source_device")) {
            "phone" -> "手机"
            "windows" -> "Windows"
            else -> entry.optString("source_name")
        }

    private fun escape(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}
