package com.xiaoying.journal

import java.io.File

internal object JournalLocalFilePolicy {
    fun resolve(
        path: String,
        roots: List<File>,
        allowCachedFile: (File) -> Boolean,
    ): File? {
        val canonicalRoots = roots.map(File::getCanonicalFile)
        val file = File(path).canonicalFile
        val allowed = allowCachedFile(file) ||
            canonicalRoots.any {
                file.path.startsWith(it.path + File.separator)
            }
        return if (!allowed || !file.isFile) null else file
    }
}
