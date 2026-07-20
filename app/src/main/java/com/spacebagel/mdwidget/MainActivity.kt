package com.spacebagel.mdwidget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val sharedPrefs = getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var selectedUri by remember { mutableStateOf(sharedPrefs.getString("file_uri", null)) }
                    var useSystemTheme by remember { mutableStateOf(sharedPrefs.getBoolean("use_system_theme", true)) }
                    
                    var bgHex by remember { mutableStateOf(sharedPrefs.getString("widget_bg_hex", "#FF444444") ?: "#FF444444") }
                    var textHex by remember { mutableStateOf(sharedPrefs.getString("widget_text_hex", "#FFFFFFFF") ?: "#FFFFFFFF") }
                    var checkHex by remember { mutableStateOf(sharedPrefs.getString("widget_check_hex", "#FF6200EE") ?: "#FF6200EE") }
                    
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    val uriHandler = LocalUriHandler.current

                    val updateWidget = {
                        scope.launch {
                            try {
                                val manager = androidx.glance.appwidget.GlanceAppWidgetManager(context)
                                val ids = manager.getGlanceIds(MdWidget::class.java)
                                ids.forEach { id ->
                                    androidx.glance.appwidget.state.updateAppWidgetState(context, id) { prefs ->
                                        val current = prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] ?: 0L
                                        prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] = current + 1
                                    }
                                }
                                MdWidget().updateAll(context)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }

                    val launcher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri: Uri? ->
                        uri?.let {
                            val takeFlags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            try {
                                context.contentResolver.takePersistableUriPermission(it, takeFlags)
                                sharedPrefs.edit().putString("file_uri", it.toString()).apply()
                                selectedUri = it.toString()
                                updateWidget()
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Widget Setup",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(top = 32.dp, bottom = 16.dp)
                        )
                        
                        // File Selection Section
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (selectedUri != null) {
                                    Text("Selected File: $selectedUri", style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                Button(onClick = { launcher.launch(arrayOf("*/*")) }) {
                                    Text(if (selectedUri == null) "Select .md File" else "Select File")
                                }
                            }
                        }

                        // Settings Section
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Widget Appearance", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Use System Theme", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = useSystemTheme,
                                        onCheckedChange = { 
                                            useSystemTheme = it
                                            sharedPrefs.edit().putBoolean("use_system_theme", it).apply()
                                            updateWidget()
                                        }
                                    )
                                }
                                
                                if (!useSystemTheme) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    
                                    val saveHex = { key: String, hex: String ->
                                        sharedPrefs.edit().putString(key, hex).apply()
                                        updateWidget()
                                    }

                                    ColorPickerSetting(
                                        title = "Background Color",
                                        currentHex = bgHex,
                                        onColorChanged = { bgHex = it; saveHex("widget_bg_hex", it) }
                                    )
                                    Divider(modifier = Modifier.padding(vertical = 8.dp))
                                    
                                    ColorPickerSetting(
                                        title = "Text Color",
                                        currentHex = textHex,
                                        onColorChanged = { textHex = it; saveHex("widget_text_hex", it) }
                                    )
                                    Divider(modifier = Modifier.padding(vertical = 8.dp))
                                    
                                    ColorPickerSetting(
                                        title = "Checkbox Color",
                                        currentHex = checkHex,
                                        onColorChanged = { checkHex = it; saveHex("widget_check_hex", it) }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))
                        
                        // Developer Info
                        Text("Developed by spacebagel", style = MaterialTheme.typography.bodyMedium)
                        Row(modifier = Modifier.padding(top = 8.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            TextButton(onClick = { uriHandler.openUri("https://github.com/spacebagel") }) {
                                Text("GitHub")
                            }
                            TextButton(onClick = { uriHandler.openUri("https://t.me/pulpvr") }) {
                                Text("Telegram")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ColorPickerSetting(
    title: String,
    currentHex: String,
    onColorChanged: (String) -> Unit
) {
    var textValue by remember(currentHex) { mutableStateOf(currentHex) }
    
    var colorInt = android.graphics.Color.DKGRAY
    try { colorInt = android.graphics.Color.parseColor(currentHex) } catch (e: Exception) {}
    
    val alpha = android.graphics.Color.alpha(colorInt) / 255f
    val baseColor = android.graphics.Color.rgb(
        android.graphics.Color.red(colorInt),
        android.graphics.Color.green(colorInt),
        android.graphics.Color.blue(colorInt)
    )

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Opacity: ${(alpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(90.dp))
            Slider(
                value = alpha,
                onValueChange = { newAlpha ->
                    val newColorInt = android.graphics.Color.argb(
                        (newAlpha * 255).toInt(),
                        android.graphics.Color.red(baseColor),
                        android.graphics.Color.green(baseColor),
                        android.graphics.Color.blue(baseColor)
                    )
                    onColorChanged(String.format("#%08X", newColorInt))
                },
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f)
            )
        }
        
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            val colors = listOf(
                Color.Black, Color.DarkGray, Color.LightGray, Color.White, 
                Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFE53935), Color(0xFF8E24AA)
            )
            colors.forEach { composeColor ->
                val presetBase = composeColor.toArgb()
                val isSelected = baseColor == android.graphics.Color.rgb(
                    android.graphics.Color.red(presetBase),
                    android.graphics.Color.green(presetBase),
                    android.graphics.Color.blue(presetBase)
                )
                Surface(
                    modifier = Modifier.size(32.dp),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = composeColor,
                    onClick = {
                        val newColorInt = android.graphics.Color.argb(
                            (alpha * 255).toInt(),
                            android.graphics.Color.red(presetBase),
                            android.graphics.Color.green(presetBase),
                            android.graphics.Color.blue(presetBase)
                        )
                        onColorChanged(String.format("#%08X", newColorInt))
                    },
                    border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else androidx.compose.foundation.BorderStroke(1.dp, Color.Gray)
                ) {}
            }
        }
        
        OutlinedTextField(
            value = textValue,
            onValueChange = { newHex ->
                textValue = newHex
                try {
                    android.graphics.Color.parseColor(newHex)
                    onColorChanged(newHex)
                } catch (e: Exception) {
                    // Let user finish typing invalid hex without crashing
                }
            },
            label = { Text("Custom HEX (#AARRGGBB)") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall
        )
    }
}
