package com.spacebagel.mdwidget

import android.content.Context
import android.content.Intent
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.InputStreamReader

class ProcessTextActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val processedText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim() ?: ""
        val sharedPrefs = getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
        val instantAdd = sharedPrefs.getBoolean("instant_process_text", true)

        if (instantAdd && processedText.isNotBlank()) {
            val uriString = sharedPrefs.getString("file_uri", null)
            if (uriString != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val uri = Uri.parse(uriString)
                        val content = contentResolver.openInputStream(uri)?.use {
                            InputStreamReader(it).readText()
                        } ?: ""

                        val updatedContent = MarkdownParser.addTaskToContent(content, processedText)

                        contentResolver.openOutputStream(uri, "w")?.use {
                            it.write(updatedContent.toByteArray())
                        }

                        val manager = GlanceAppWidgetManager(this@ProcessTextActivity)
                        val ids = manager.getGlanceIds(MdWidget::class.java)
                        ids.forEach { id ->
                            updateAppWidgetState(this@ProcessTextActivity, id) { prefs ->
                                val current = prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] ?: 0L
                                prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] = current + 1
                            }
                        }
                        MdWidget().updateAll(this@ProcessTextActivity)

                        CoroutineScope(Dispatchers.Main).launch {
                            Toast.makeText(this@ProcessTextActivity, "Added to widget: $processedText", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        CoroutineScope(Dispatchers.Main).launch {
                            Toast.makeText(this@ProcessTextActivity, "Error adding to widget", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                }
                return
            }
        }

        // Confirmation Dialog Fallback
        setContent {
            MaterialTheme {
                var taskText by remember { mutableStateOf(processedText) }
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val uriString = remember { sharedPrefs.getString("file_uri", null) }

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
                                text = "Add Selection to Widget",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            if (uriString == null) {
                                Text(
                                    text = "No .md file selected in settings.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                                TextButton(onClick = { finish() }) {
                                    Text("Close")
                                }
                            } else {
                                OutlinedTextField(
                                    value = taskText,
                                    onValueChange = { taskText = it },
                                    label = { Text("Task text") },
                                    singleLine = false,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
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

                                                        val updatedContent = MarkdownParser.addTaskToContent(content, taskText)

                                                        contentResolver.openOutputStream(uri, "w")?.use {
                                                            it.write(updatedContent.toByteArray())
                                                        }

                                                        val manager = GlanceAppWidgetManager(context)
                                                        val ids = manager.getGlanceIds(MdWidget::class.java)
                                                        ids.forEach { id ->
                                                            updateAppWidgetState(context, id) { prefs ->
                                                                val current = prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] ?: 0L
                                                                prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] = current + 1
                                                            }
                                                        }
                                                        MdWidget().updateAll(context)

                                                        launch(Dispatchers.Main) {
                                                            Toast.makeText(context, "Added to widget: $taskText", Toast.LENGTH_SHORT).show()
                                                            finish()
                                                        }
                                                    } catch (e: Exception) {
                                                        e.printStackTrace()
                                                        launch(Dispatchers.Main) {
                                                            Toast.makeText(context, "Error adding task", Toast.LENGTH_SHORT).show()
                                                            finish()
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        enabled = taskText.isNotBlank()
                                    ) {
                                        Text("Add")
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
