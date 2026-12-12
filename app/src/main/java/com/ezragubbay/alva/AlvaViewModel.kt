package com.ezragubbay.alva

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ezragubbay.alva.data.Recent
import com.ezragubbay.alva.data.Settings
import com.ezragubbay.alva.data.SettingsStore
import com.ezragubbay.alva.data.ThemeChoice
import com.ezragubbay.alva.data.TooLargeException
import com.ezragubbay.alva.data.displayName
import com.ezragubbay.alva.data.keepAccess
import com.ezragubbay.alva.data.readText
import com.ezragubbay.alva.data.writeText
import com.ezragubbay.alva.ui.editor.Edit
import com.ezragubbay.alva.ui.editor.continueList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_UNDO = 150
private const val UNDO_PAUSE_MS = 900L

/** The open file: its text, where it lives, and its undo history. */
class Document(uri: Uri?, name: String, text: String, saved: Boolean) {
    var uri by mutableStateOf(uri)
    var name by mutableStateOf(name)
    var value by mutableStateOf(TextFieldValue(text))
    var savedText by mutableStateOf(if (saved) text else null)
    val dirty by derivedStateOf { value.text != savedText }

    private val undo = ArrayDeque<TextFieldValue>()
    private val redo = ArrayDeque<TextFieldValue>()
    private var lastEdit = 0L
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    /** Takes a new value from the keyboard or a formatting button. Typing within a short pause is one undo step. */
    fun set(next: TextFieldValue, ownStep: Boolean = false) {
        if (next.text != value.text) {
            val now = SystemClock.elapsedRealtime()
            if (ownStep || undo.isEmpty() || now - lastEdit > UNDO_PAUSE_MS) {
                undo.addLast(value)
                if (undo.size > MAX_UNDO) undo.removeFirst()
            }
            lastEdit = if (ownStep) 0L else now
            redo.clear()
        }
        value = next
        flags()
    }

    fun undo() {
        val previous = undo.removeLastOrNull() ?: return
        redo.addLast(value)
        value = previous.copy(composition = null)
        lastEdit = 0L
        flags()
    }

    fun redo() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(value)
        value = next.copy(composition = null)
        lastEdit = 0L
        flags()
    }

    private fun flags() {
        canUndo = undo.isNotEmpty()
        canRedo = redo.isNotEmpty()
    }
}

class AlvaViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val draft = File(app.filesDir, "draft.md")
    private var started = false

    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var document by mutableStateOf<Document?>(null)
        private set
    var reading by mutableStateOf(true)
    var message by mutableStateOf<String?>(null)

    /** First start of the process: the file Alva was asked to open, else an unsaved draft, else the last open file. */
    fun start(asked: Uri?) {
        if (started) return
        started = true
        viewModelScope.launch {
            val recovered = withContext(Dispatchers.IO) { if (draft.isFile) draft.readText().also { draft.delete() } else null }
            when {
                asked != null -> {
                    open(asked)
                    if (recovered != null) withContext(Dispatchers.IO) { draft.writeText(recovered) }
                }
                recovered != null -> {
                    document = Document(null, "Untitled.md", recovered, saved = false)
                    reading = false
                }
                else -> store.settings.first().lastOpen?.let { open(Uri.parse(it), quiet = true) }
            }
        }
    }

    /** Opens another file; what is open now is saved or kept as a draft first. */
    fun openFromOutside(uri: Uri) {
        viewModelScope.launch {
            keep()
            open(uri)
        }
    }

    fun openPicked(uri: Uri) {
        viewModelScope.launch { open(uri) }
    }

    private suspend fun open(uri: Uri, quiet: Boolean = false) {
        val context = getApplication<Application>()
        try {
            val text = readText(context, uri)
            keepAccess(context, uri)
            val name = displayName(context, uri)
            document = Document(uri, name, text, saved = true)
            reading = true
            store.addRecent(Recent(uri.toString(), name))
            store.setLastOpen(uri.toString())
        } catch (_: TooLargeException) {
            if (!quiet) message = "This file is too large to open (the limit is 4 MB)."
        } catch (_: Exception) {
            store.removeRecent(uri.toString())
            store.setLastOpen(null)
            if (!quiet) message = "Could not open the file. It may have been moved or deleted."
        }
    }

    fun newDocument() {
        document = Document(null, "Untitled.md", "", saved = true)
        reading = false
    }

    /** Saves to the file's own place. [needsPlace] is called instead when it has none yet. */
    fun save(needsPlace: () -> Unit) {
        val doc = document ?: return
        val uri = doc.uri ?: return needsPlace()
        viewModelScope.launch {
            if (!write(doc, uri)) message = "Could not save to this file. Use Save as to choose another place."
        }
    }

    fun saveAs(uri: Uri) {
        val doc = document ?: return
        viewModelScope.launch {
            if (write(doc, uri)) {
                val context = getApplication<Application>()
                keepAccess(context, uri)
                doc.uri = uri
                doc.name = displayName(context, uri)
                store.addRecent(Recent(uri.toString(), doc.name))
                store.setLastOpen(uri.toString())
            } else {
                message = "Could not save the file."
            }
        }
    }

    private suspend fun write(doc: Document, uri: Uri): Boolean {
        val text = doc.value.text
        return try {
            writeText(getApplication(), uri, text)
            doc.savedText = text
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Leaves the document. Unsaved text in a file that has a place is saved; [discard] drops it instead. */
    fun close(discard: Boolean = false) {
        val doc = document ?: return
        viewModelScope.launch {
            val uri = doc.uri
            if (!discard && doc.dirty && uri != null && !write(doc, uri)) {
                message = "Could not save to this file. Use Save as to choose another place."
                return@launch
            }
            document = null
            store.setLastOpen(null)
            if (uri == null || discard) withContext(Dispatchers.IO) { draft.delete() }
        }
    }

    /** Alva is going to the background and may be closed by the system: nothing typed may be lost. */
    fun onBackground() {
        viewModelScope.launch { withContext(NonCancellable) { keep() } }
    }

    private suspend fun keep() {
        val doc = document ?: return
        if (!doc.dirty) return
        val uri = doc.uri
        if (uri != null && write(doc, uri)) return
        val text = doc.value.text
        withContext(Dispatchers.IO) { runCatching { draft.writeText(text) } }
    }

    fun type(next: TextFieldValue) {
        val doc = document ?: return
        val old = doc.value
        val caret = next.selection.start
        val brokeLine =
            next.selection.collapsed &&
                old.selection.collapsed &&
                next.text.length == old.text.length + 1 &&
                caret == old.selection.start + 1 &&
                next.text[caret - 1] == '\n'
        val continued = if (brokeLine) continueList(next.text, caret) else null
        doc.set(if (continued == null) next else TextFieldValue(continued.text, TextRange(continued.start, continued.end)))
    }

    fun format(change: (Edit) -> Edit) {
        val doc = document ?: return
        val value = doc.value
        val edit = change(Edit(value.text, value.selection.min, value.selection.max))
        doc.set(TextFieldValue(edit.text, TextRange(edit.start, edit.end)), ownStep = true)
    }

    fun setTheme(choice: ThemeChoice) {
        viewModelScope.launch { store.setTheme(choice) }
    }

    fun setScale(scale: Float) {
        viewModelScope.launch { store.setScale(scale) }
    }

    fun forget(recent: Recent) {
        viewModelScope.launch { store.removeRecent(recent.uri) }
    }
}
