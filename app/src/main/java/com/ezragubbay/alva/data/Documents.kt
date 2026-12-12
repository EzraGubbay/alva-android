package com.ezragubbay.alva.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Larger files are refused: a phone text field cannot hold them. */
const val MAX_BYTES = 4 * 1024 * 1024

class TooLargeException : IOException()

suspend fun readText(context: Context, uri: Uri): String =
    withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open")
        val bytes =
            stream.use {
                val head = it.readNBytesCompat(MAX_BYTES + 1)
                if (head.size > MAX_BYTES) throw TooLargeException()
                head
            }
        bytes.toString(Charsets.UTF_8).removePrefix("﻿")
    }

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

suspend fun writeText(context: Context, uri: Uri, text: String) =
    withContext(Dispatchers.IO) {
        // "wt" truncates: without it a shorter text leaves the old tail in the file.
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot write")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

fun displayName(context: Context, uri: Uri): String {
    val fromProvider =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
    return fromProvider ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Untitled.md"
}

/** Keeps access to a picked file across restarts. Files handed over by another app cannot be kept; that is fine. */
fun keepAccess(context: Context, uri: Uri) {
    val both = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    runCatching { context.contentResolver.takePersistableUriPermission(uri, both) }
        .recoverCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}
