package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

private const val SESSION_FILE = "session.json"

/** Desktop session file is readable and writable only by the current user. */
private class JvmSessionStorage(private val file: File) : SessionStorage {
    override fun read(): String? = runCatching {
        if (file.exists()) file.readText() else null
    }.getOrNull()

    override fun write(value: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(value)
            restrictPermissions(file)
        }
    }

    override fun clear() {
        runCatching { if (file.exists()) file.delete() }
    }

    private fun restrictPermissions(target: File) {
        runCatching {
            Files.setPosixFilePermissions(
                target.toPath(),
                PosixFilePermissions.fromString("rw-------"),
            )
        }.recoverCatching {
            target.setReadable(false, false)
            target.setWritable(false, false)
            target.setExecutable(false, false)
            target.setReadable(true, true)
            target.setWritable(true, true)
        }
    }
}

@Composable
actual fun rememberSessionStorage(): SessionStorage = remember {
    JvmSessionStorage(
        File(System.getProperty("user.home"), ".shubham-power-connect/$SESSION_FILE")
    )
}
