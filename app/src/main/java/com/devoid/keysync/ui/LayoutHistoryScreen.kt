package com.devoid.keysync.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devoid.keysync.MainActivityViewModel
import com.devoid.keysync.model.LayoutSnapshot
import com.devoid.keysync.service.FloatingBubbleService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayoutHistoryScreen(viewModel: MainActivityViewModel, onNavigateBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val packages by viewModel.addedPackages.collectAsState()
    val overlayRunning by FloatingBubbleService.isRunning.collectAsState()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val pkg = selected ?: packages.firstOrNull()
    val history by remember(pkg) {
        if (pkg != null) viewModel.layoutHistory(pkg) else flowOf(emptyList<LayoutSnapshot>())
    }.collectAsState(initial = emptyList())
    var pendingExportId by rememberSaveable { mutableStateOf(0L) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val snap = history.firstOrNull { it.id == pendingExportId }
        val p = pkg
        if (uri != null && snap != null && p != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        ctx.contentResolver.openOutputStream(uri)!!.use { out ->
                            out.write(viewModel.exportLayoutJson(p, snap.items).toByteArray())
                        }
                    }.isSuccess
                }
                Toast.makeText(ctx, if (ok) "Layout exported" else "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        ctx.contentResolver.openInputStream(uri)!!.use { s ->
                            s.readBytes().takeIf { it.size <= 2_000_000 }?.toString(Charsets.UTF_8)
                        }
                    }.getOrNull()
                }
                val imported = text?.let { viewModel.importLayoutJson(it) }
                if (imported != null) selected = imported
                Toast.makeText(
                    ctx,
                    if (imported != null) "Layout imported. The previous one is kept in history."
                    else "Not a valid OpenMapper layout file",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Scaffold(topBar = {
        CenterAlignedTopAppBar(
            title = { Text("Layout history", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    enabled = !overlayRunning,
                    onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }
                ) { Text("Import") }
            }
        )
    }) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (overlayRunning) {
                Text(
                    "Close the overlay to restore or import layouts, otherwise the open overlay would overwrite them.",
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (pkg == null) {
                Text("Add an app on the main screen first. Every saved version of its layout will show up here.")
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(packages, key = { it }) { p ->
                        FilterChip(
                            selected = p == pkg,
                            onClick = { selected = p },
                            label = { Text(remember(p) { viewModel.getPackageLabel(p) }) }
                        )
                    }
                }
                if (history.isEmpty()) {
                    Text("No saved versions yet. A version is stored every time you close the overlay editor after changing the layout.")
                }
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(history, key = { _, s -> s.id }) { index, snap ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (index == 0) "${snap.label} (current)" else snap.label,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${DateFormat.getDateTimeInstance().format(Date(snap.id))} - ${snap.items.size} items",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (index > 0) {
                                        Button(
                                            enabled = !overlayRunning,
                                            onClick = {
                                                viewModel.restoreLayout(pkg, snap)
                                                Toast.makeText(ctx, "Layout restored", Toast.LENGTH_SHORT).show()
                                            }
                                        ) { Text("Restore") }
                                    }
                                    OutlinedButton(onClick = {
                                        pendingExportId = snap.id
                                        exportLauncher.launch("openmapper-${pkg}-layout.json")
                                    }) { Text("Export") }
                                    if (index > 0) {
                                        TextButton(onClick = { viewModel.deleteLayoutSnapshot(pkg, snap.id) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.tertiary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
