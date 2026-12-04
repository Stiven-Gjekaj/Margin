package io.github.stivengjekaj.margin.core.data.util

import java.io.File
import java.io.FileOutputStream

/** Crash-safe writes for files in app storage. */
object AtomicFiles {
    /** Writes to a temporary file, syncs it to disk, then renames it over [target]. */
    fun writeText(target: File, text: String) = writeBytes(target, text.toByteArray(Charsets.UTF_8))

    fun writeBytes(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, ".${target.name}.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        if (!tmp.renameTo(target)) {
            // Some file systems do not rename over a file that exists.
            target.delete()
            check(tmp.renameTo(target)) { "Cannot replace ${target.name}" }
        }
    }
}
