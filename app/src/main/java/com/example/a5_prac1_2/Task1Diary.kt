package com.example.a5_prac1_2

import android.content.Context
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiaryEntry(
    val fileName: String,
    val title: String,
    val content: String,
    val createdAt: Long
) {
    val preview: String
        get() = content.replace("\n", " ").take(40)

    val formattedDate: String
        get() = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(createdAt))
}

class DiaryViewModel(private val context: Context) : ViewModel() {
    private val _entries = mutableStateListOf<DiaryEntry>()
    val entries: List<DiaryEntry> get() = _entries

    init {
        loadEntriesOnce()
    }

    private fun loadEntriesOnce() {
        val files = context.filesDir.listFiles()
            ?.filter { it.isFile && it.extension == "txt" }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

        _entries.clear()
        _entries.addAll(files.mapNotNull { file -> readEntryFromFile(file) })
    }

    fun saveEntry(existingFileName: String?, title: String, content: String) {
        val safeTitle = title.trim()
            .replace(Regex("[^a-zA-Zа-яА-Я0-9_]"), "_")
            .take(20)

        val timestamp = System.currentTimeMillis()
        val fileName = existingFileName ?: buildString {
            append(timestamp)
            if (safeTitle.isNotBlank()) {
                append("_")
                append(safeTitle)
            }
            append(".txt")
        }

        val file = File(context.filesDir, fileName)
        val createdAt = existingFileName?.let {
            _entries.firstOrNull { entry -> entry.fileName == it }?.createdAt
        } ?: timestamp

        file.writeText(
            buildString {
                appendLine(title)
                appendLine("<<<ENTRY_SEPARATOR>>>")
                append(content)
            }
        )

        val newEntry = DiaryEntry(
            fileName = fileName,
            title = title,
            content = content,
            createdAt = createdAt
        )

        if (existingFileName == null) {
            _entries.add(0, newEntry)
        } else {
            val index = _entries.indexOfFirst { it.fileName == existingFileName }
            if (index >= 0) {
                _entries[index] = newEntry
            }
        }
    }

    fun deleteEntry(fileName: String) {
        File(context.filesDir, fileName).delete()
        _entries.removeAll { it.fileName == fileName }
    }

    fun getEntry(fileName: String): DiaryEntry? {
        return _entries.firstOrNull { it.fileName == fileName }
    }

    private fun readEntryFromFile(file: File): DiaryEntry? {
        return try {
            val text = file.readText()
            val parts = text.split("<<<ENTRY_SEPARATOR>>>")
            val title = parts.getOrNull(0)?.trim().orEmpty()
            val content = parts.getOrNull(1)?.trimStart('\n').orEmpty()

            DiaryEntry(
                fileName = file.name,
                title = title,
                content = content,
                createdAt = file.name.substringBefore("_").substringBefore(".").toLongOrNull()
                    ?: file.lastModified()
            )
        } catch (_: Exception) {
            null
        }
    }
}

class DiaryViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return DiaryViewModel(context.applicationContext) as T
    }
}

private sealed class DiaryScreen {
    data object List : DiaryScreen()
    data class Editor(val fileName: String?) : DiaryScreen()
}

@Composable
fun DiaryApp() {
    val context = LocalContext.current
    val viewModel: DiaryViewModel = viewModel(factory = DiaryViewModelFactory(context))

    var currentScreen by remember { mutableStateOf<DiaryScreen>(DiaryScreen.List) }

    when (val screen = currentScreen) {
        is DiaryScreen.List -> DiaryListScreen(
            entries = viewModel.entries,
            onAddClick = { currentScreen = DiaryScreen.Editor(null) },
            onEntryClick = { fileName -> currentScreen = DiaryScreen.Editor(fileName) },
            onDeleteClick = { fileName -> viewModel.deleteEntry(fileName) }
        )

        is DiaryScreen.Editor -> DiaryEditorScreen(
            entry = screen.fileName?.let { viewModel.getEntry(it) },
            onBack = { currentScreen = DiaryScreen.List },
            onSave = { existingFileName, title, content ->
                viewModel.saveEntry(existingFileName, title, content)
                currentScreen = DiaryScreen.List
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryListScreen(
    entries: List<DiaryEntry>,
    onAddClick: () -> Unit,
    onEntryClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<DiaryEntry?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Личный дневник") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Новая запись")
            }
        }
    ) { padding ->
        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "У вас пока нет записей",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Нажмите +, чтобы создать первую.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries, key = { it.fileName }) { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onEntryClick(entry.fileName) },
                                onLongClick = { deleteTarget = entry }
                            )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (entry.title.isBlank()) "Без заголовка" else entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = entry.formattedDate)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = entry.preview)
                        }
                    }
                }
            }
        }

        if (deleteTarget != null) {
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                title = { Text("Удалить запись?") },
                text = { Text("Запись будет удалена без возможности восстановления.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteClick(deleteTarget!!.fileName)
                            deleteTarget = null
                        }
                    ) {
                        Text("Удалить")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) {
                        Text("Отмена")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryEditorScreen(
    entry: DiaryEntry?,
    onBack: () -> Unit,
    onSave: (String?, String, String) -> Unit
) {
    var title by rememberSaveable(entry?.fileName) { mutableStateOf(entry?.title.orEmpty()) }
    var content by rememberSaveable(entry?.fileName) { mutableStateOf(entry?.content.orEmpty()) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(if (entry == null) "Новая запись" else "Редактирование") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Заголовок (опционально)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Текст записи") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                minLines = 8
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        if (content.isNotBlank() || title.isNotBlank()) {
                            onSave(entry?.fileName, title, content)
                        }
                    }
                ) {
                    Text("Сохранить запись")
                }

                Button(onClick = onBack) {
                    Text("Назад")
                }
            }
        }
    }
}