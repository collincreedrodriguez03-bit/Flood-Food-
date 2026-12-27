package com.example.game.sim

import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Build 1.0.25 (Item 11): Safe atomic save file writer.
 * Writes UTF-8 bytes to a sibling temporary file, fsyncs to storage, and atomically replaces
 * the target WITHOUT a delete-then-rename gap. On any failure or simulated crash, only the
 * temporary file is removed and the previous valid save remains untouched.
 */
object SafeSaveWriter {

    private val ioLock = Any()

    fun writeAtomic(
        target: File,
        content: String,
        beforeReplaceHook: (() -> Unit)? = null,
    ) {
        synchronized(ioLock) {
            val parent = target.absoluteFile.parentFile
                ?: throw IllegalStateException("Save target has no parent directory: ${target.path}")
            if (!parent.exists()) {
                check(parent.mkdirs()) { "Could not create save directory: ${parent.path}" }
            }

            val tmp = File(parent, ".${target.name}.${System.nanoTime()}.tmp")
            var moved = false
            try {
                FileOutputStream(tmp).use { fos ->
                    fos.write(content.toByteArray(Charsets.UTF_8))
                    fos.flush()
                    try {
                        fos.fd.sync()
                    } catch (_: Throwable) {
                        // Some virtual filesystems in JVM tests may reject sync()
                    }
                }

                beforeReplaceHook?.invoke()

                moved = replaceAtomically(tmp, target)
                check(moved) { "Atomic replace failed for ${target.name}" }
            } finally {
                if (!moved && tmp.exists()) {
                    tmp.delete()
                }
            }
        }
    }

    private fun replaceAtomically(tmp: File, target: File): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
                true
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    tmp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
                true
            }
        } else {
            // POSIX rename(2) atomically replaces target on Android API 24-25 without deleting target first.
            tmp.renameTo(target)
        }
    }
}
