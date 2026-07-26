package com.spacebagel.mdwidget

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.InputStreamReader

class EditTaskActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val lineIndex = intent.getIntExtra("line_index", -1)
        val initialText = intent.getStringExtra("task_text") ?: ""

        if (lineIndex == -1) {
            finish()
            return
        }

        setContent {
            MaterialTheme {
                var taskText by remember { mutableStateOf(initialText) }
                val context = LocalContext.current
                val scope = rememberCoroutineScope()

                val sharedPrefs = remember { getSharedPreferences("widget_prefs", Context.MODE_PRIVATE) }
                val uriString = remember { sharedPrefs.getString("file_uri", null) }

                suspend fun refreshWidgets(context: Context) {
                    val manager = GlanceAppWidgetManager(context)
                    val ids = manager.getGlanceIds(MdWidget::class.java)
                    ids.forEach { id ->
                        updateAppWidgetState(context, id) { prefs ->
                            val current = prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] ?: 0L
                            prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] = current + 1
                        }
                    }
                    MdWidget().updateAll(context)
                }

                Dialog(onDismissRequest = { finish() }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Edit Task",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            if (uriString == null) {
                                Text(
                                    text = "No .md file selected.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                TextButton(onClick = { finish() }) {
                                    Text("Close")
                                }
                            } else {
                                OutlinedTextField(
                                    value = taskText,
                                    onValueChange = { taskText = it },
                                    label = { Text("Task description") },
                                    singleLine = false,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                try {
                                                    val uri = Uri.parse(uriString)
                                                    val content = contentResolver.openInputStream(uri)?.use {
                                                        InputStreamReader(it).readText()
                                                    } ?: ""

                                                    val updatedContent = MarkdownParser.deleteTaskInContent(content, lineIndex)

                                                    contentResolver.openOutputStream(uri, "w")?.use {
                                                        it.write(updatedContent.toByteArray())
                                                    }

                                                    refreshWidgets(context)

                                                    launch(Dispatchers.Main) {
                                                        Toast.makeText(context, "Task deleted", Toast.LENGTH_SHORT).show()
                                                        finish()
                                                    }
                                                } catch (e: Exception) {
                                                    e.printStackTrace()
                                                    launch(Dispatchers.Main) {
                                                        Toast.makeText(context, "Error deleting task", Toast.LENGTH_SHORT).show()
                                                        finish()
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }

                                    Row {
                                        TextButton(onClick = { finish() }) {
                                            Text("Cancel")
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                if (taskText.isNotBlank()) {
                                                    scope.launch(Dispatchers.IO) {
                                                        try {
                                                            val uri = Uri.parse(uriString)
                                                            val content = contentResolver.openInputStream(uri)?.use {
                                                                InputStreamReader(it).readText()
                                                            } ?: ""

                                                            val updatedContent = MarkdownParser.editTaskInContent(content, lineIndex, taskText)

                                                            contentResolver.openOutputStream(uri, "w")?.use {
                                                                it.write(updatedContent.toByteArray())
                                                            }

                                                            refreshWidgets(context)

                                                            launch(Dispatchers.Main) {
                                                                Toast.makeText(context, "Task updated", Toast.LENGTH_SHORT).show()
                                                                finish()
                                                            }
                                                        } catch (e: Exception) {
                                                            e.printStackTrace()
                                                            launch(Dispatchers.Main) {
                                                                Toast.makeText(context, "Error updating task", Toast.LENGTH_SHORT).show()
                                                                finish()
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = taskText.isNotBlank()
                                        ) {
                                            Text("Save")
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
