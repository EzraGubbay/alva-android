package com.ezragubbay.alva.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ezragubbay.alva.AlvaViewModel
import com.ezragubbay.alva.Document
import com.ezragubbay.alva.data.MAX_SCALE
import com.ezragubbay.alva.data.MIN_SCALE
import com.ezragubbay.alva.data.Recent
import com.ezragubbay.alva.data.Settings
import com.ezragubbay.alva.data.ThemeChoice
import com.ezragubbay.alva.markdown.Block
import com.ezragubbay.alva.markdown.parseMarkdown
import com.ezragubbay.alva.ui.editor.Editor
import com.ezragubbay.alva.ui.editor.FormatBar
import com.ezragubbay.alva.ui.reading.ReadingView
import com.ezragubbay.alva.ui.theme.LocalAlvaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val OPEN_TYPES = arrayOf("text/markdown", "text/x-markdown", "text/plain", "application/octet-stream")

@Composable
fun AlvaApp(model: AlvaViewModel, settings: Settings) {
    val snackbar = remember { SnackbarHostState() }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::openPicked) }
    val saveAs =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) {
            it?.let(model::saveAs)
        }
    LaunchedEffect(model.message) {
        model.message?.let {
            snackbar.showSnackbar(it)
            model.message = null
        }
    }
    val document = model.document
    if (document == null) {
        HomeScreen(model, settings, snackbar, onOpen = { open.launch(OPEN_TYPES) })
    } else {
        DocumentScreen(model, document, settings, snackbar, onSaveAs = { saveAs.launch(document.name) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(model: AlvaViewModel, settings: Settings, snackbar: SnackbarHostState, onOpen: () -> Unit) {
    val colors = LocalAlvaColors.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Alva", style = MaterialTheme.typography.headlineMedium) },
                actions = { SettingsMenu(model, settings) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                        Text("Open file", Modifier.padding(start = 8.dp))
                    }
                    FilledTonalButton(onClick = model::newDocument, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("New file", Modifier.padding(start = 8.dp))
                    }
                }
            }
            if (settings.recents.isEmpty()) {
                item {
                    Text(
                        "Files you open appear here.",
                        Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                        color = colors.muted,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                item {
                    Text(
                        "RECENT",
                        Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                        color = colors.muted,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                items(settings.recents, key = { it.uri }) { recent -> RecentRow(recent, model) }
            }
        }
    }
}

@Composable
private fun RecentRow(recent: Recent, model: AlvaViewModel) {
    val colors = LocalAlvaColors.current
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { model.openPicked(android.net.Uri.parse(recent.uri)) }
                .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                recent.name,
                Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = { model.forget(recent) }) {
                Icon(Icons.Outlined.Close, contentDescription = "Remove from recent files", tint = colors.muted)
            }
        }
        HorizontalDivider(Modifier.padding(start = 20.dp), color = colors.rule2)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentScreen(
    model: AlvaViewModel,
    document: Document,
    settings: Settings,
    snackbar: SnackbarHostState,
    onSaveAs: () -> Unit,
) {
    val colors = LocalAlvaColors.current
    var askUnsaved by remember { mutableStateOf(false) }
    val leave = {
        if (document.dirty && document.uri == null) askUnsaved = true else model.close()
    }
    BackHandler(onBack = leave)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        (if (document.dirty) "• " else "") + document.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close file")
                    }
                },
                actions = {
                    if (document.dirty) {
                        IconButton(onClick = { model.save(onSaveAs) }) {
                            Icon(Icons.Outlined.Save, contentDescription = "Save")
                        }
                    }
                    IconButton(onClick = { model.reading = !model.reading }) {
                        if (model.reading) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                        } else {
                            Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = "Read")
                        }
                    }
                    SettingsMenu(model, settings, onSaveAs)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.bg),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // The text size setting scales every size given in sp, in both views.
        val density = LocalDensity.current
        val scaled = remember(density, settings.scale) { Density(density.density, density.fontScale * settings.scale) }
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            CompositionLocalProvider(LocalDensity provides scaled) {
                if (model.reading) {
                    val text = document.value.text
                    val blocks by produceState<List<Block>?>(null, text) {
                        value = withContext(Dispatchers.Default) { parseMarkdown(text) }
                    }
                    val list = rememberLazyListState()
                    blocks?.let { ReadingView(it, list, Modifier.weight(1f)) }
                } else {
                    Box(Modifier.weight(1f)) { Editor(document.value, model::type) }
                }
            }
            if (!model.reading) {
                FormatBar(document.canUndo, document.canRedo, document::undo, document::redo, model::format)
            }
        }
    }
    if (askUnsaved) {
        AlertDialog(
            onDismissRequest = { askUnsaved = false },
            title = { Text("Save this file?") },
            text = { Text("It has not been saved anywhere yet.") },
            confirmButton = {
                TextButton(onClick = {
                    askUnsaved = false
                    onSaveAs()
                }) { Text("Save as") }
            },
            dismissButton = {
                TextButton(onClick = {
                    askUnsaved = false
                    model.close(discard = true)
                }) { Text("Discard") }
            },
        )
    }
}

@Composable
private fun SettingsMenu(model: AlvaViewModel, settings: Settings, onSaveAs: (() -> Unit)? = null) {
    var shown by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { shown = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More") }
        DropdownMenu(expanded = shown, onDismissRequest = { shown = false }) {
            if (onSaveAs != null) {
                DropdownMenuItem(text = { Text("Save as…") }, onClick = {
                    shown = false
                    onSaveAs()
                })
                HorizontalDivider()
            }
            DropdownMenuItem(
                text = { Text("Larger text") },
                enabled = settings.scale < MAX_SCALE - 0.01f,
                onClick = { model.setScale(settings.scale + 0.1f) },
            )
            DropdownMenuItem(
                text = { Text("Smaller text") },
                enabled = settings.scale > MIN_SCALE + 0.01f,
                onClick = { model.setScale(settings.scale - 0.1f) },
            )
            HorizontalDivider()
            for (choice in ThemeChoice.entries) {
                val label =
                    when (choice) {
                        ThemeChoice.System -> "Theme: follow the phone"
                        ThemeChoice.Light -> "Theme: light"
                        ThemeChoice.Dark -> "Theme: dark"
                    }
                DropdownMenuItem(
                    text = { Text(label, fontWeight = if (choice == settings.theme) FontWeight.Bold else null) },
                    onClick = {
                        shown = false
                        model.setTheme(choice)
                    },
                )
            }
        }
    }
}
