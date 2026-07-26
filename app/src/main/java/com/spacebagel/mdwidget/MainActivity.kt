package com.spacebagel.mdwidget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch

val DEFAULT_PALETTE = listOf(
    "#FF000000", "#FF444444", "#FFCCCCCC", "#FFFFFFFF",
    "#FF1E88E5", "#FF43A047", "#FFE53935", "#FF8E24AA"
)

fun loadPalette(sharedPrefs: android.content.SharedPreferences): List<String> {
    val saved = sharedPrefs.getString("palette_colors", null)
    if (saved.isNullOrBlank()) return DEFAULT_PALETTE
    val list = saved.split(",")
    return if (list.size == 8) list else DEFAULT_PALETTE
}

fun savePalette(sharedPrefs: android.content.SharedPreferences, list: List<String>) {
    sharedPrefs.edit().putString("palette_colors", list.joinToString(",")).apply()
}

fun loadRecentFiles(context: Context, sharedPrefs: android.content.SharedPreferences): List<String> {
    val raw = sharedPrefs.getString("recent_file_uris", null) ?: return emptyList()
    val list = raw.split("\n").filter { it.isNotBlank() }
    val validList = mutableListOf<String>()
    
    for (uriStr in list) {
        try {
            val uri = Uri.parse(uriStr)
            context.contentResolver.openInputStream(uri)?.close()
            validList.add(uriStr)
        } catch (e: Exception) {
            // File deleted or permission lost -> auto prune!
        }
    }

    if (validList.size != list.size) {
        sharedPrefs.edit().putString("recent_file_uris", validList.joinToString("\n")).apply()
    }
    return validList
}

fun addRecentFile(context: Context, sharedPrefs: android.content.SharedPreferences, newUri: String) {
    val current = loadRecentFiles(context, sharedPrefs).toMutableList()
    current.remove(newUri)
    current.add(0, newUri)
    val trimmed = current.take(5)
    sharedPrefs.edit().putString("recent_file_uris", trimmed.joinToString("\n")).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val sharedPrefs = getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val context = LocalContext.current
                    val prefKey = { key: String -> if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) "${key}_$appWidgetId" else key }

                    var widgetName by remember { mutableStateOf(sharedPrefs.getString(prefKey("widget_name"), "MdWidget") ?: "MdWidget") }
                    var selectedUri by remember { mutableStateOf(sharedPrefs.getString(prefKey("file_uri"), sharedPrefs.getString("file_uri", null))) }
                    var recentFiles by remember { mutableStateOf(loadRecentFiles(context, sharedPrefs)) }

                    var showAdd by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("show_add"), true)) }
                    var showRefresh by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("show_refresh"), true)) }
                    var showOpen by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("show_open"), true)) }

                    var symAdd by remember { mutableStateOf(sharedPrefs.getString(prefKey("sym_add"), "+") ?: "+") }
                    var symRefresh by remember { mutableStateOf(sharedPrefs.getString(prefKey("sym_refresh"), "↻") ?: "↻") }
                    var symOpen by remember { mutableStateOf(sharedPrefs.getString(prefKey("sym_open"), "📖") ?: "📖") }
                    var symSettings by remember { mutableStateOf(sharedPrefs.getString(prefKey("sym_settings"), "⋯") ?: "⋯") }

                    var instantProcessText by remember { mutableStateOf(sharedPrefs.getBoolean("instant_process_text", true)) }
                    var showCompleted by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("show_completed"), true)) }
                    var moveCompletedBottom by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("move_completed_bottom"), false)) }
                    var showHeaders by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("show_headers"), true)) }
                    var strikethroughCompleted by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("strikethrough_completed"), true)) }
                    
                    var cornerRadiusDp by remember { mutableFloatStateOf(sharedPrefs.getInt(prefKey("widget_corner_radius"), 16).toFloat()) }
                    var fontSizeSp by remember { mutableFloatStateOf(sharedPrefs.getInt(prefKey("widget_font_size"), 14).toFloat()) }
                    var fontFamilyStr by remember { mutableStateOf(sharedPrefs.getString(prefKey("widget_font_family"), "sans-serif") ?: "sans-serif") }
                    var checkboxStyle by remember { mutableStateOf(sharedPrefs.getString(prefKey("checkbox_style"), "standard") ?: "standard") }

                    var useSystemTheme by remember { mutableStateOf(sharedPrefs.getBoolean(prefKey("use_system_theme"), true)) }
                    var bgHex by remember { mutableStateOf(sharedPrefs.getString(prefKey("widget_bg_hex"), "#FF444444") ?: "#FF444444") }
                    var textHex by remember { mutableStateOf(sharedPrefs.getString(prefKey("widget_text_hex"), "#FFFFFFFF") ?: "#FFFFFFFF") }
                    var checkHex by remember { mutableStateOf(sharedPrefs.getString(prefKey("widget_check_hex"), "#FF6200EE") ?: "#FF6200EE") }
                    
                    var paletteColors by remember { mutableStateOf(loadPalette(sharedPrefs)) }
                    var showEditPaletteDialog by remember { mutableStateOf(false) }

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

                    val selectFile = { uri: Uri ->
                        val takeFlags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        try {
                            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
                        } catch (e: Exception) {}

                        val uriStr = uri.toString()
                        sharedPrefs.edit().putString(prefKey("file_uri"), uriStr).apply()
                        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                            sharedPrefs.edit().putString("file_uri", uriStr).apply()
                        }
                        addRecentFile(context, sharedPrefs, uriStr)
                        recentFiles = loadRecentFiles(context, sharedPrefs)
                        selectedUri = uriStr
                        updateWidget()
                    }

                    val launcher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri: Uri? ->
                        uri?.let { selectFile(it) }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) "Widget #$appWidgetId Settings" else "Widget Setup",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(top = 32.dp, bottom = 16.dp)
                        )
                        
                        // Widget Name Configuration
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Widget Name", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = widgetName,
                                    onValueChange = {
                                        widgetName = it
                                        sharedPrefs.edit().putString(prefKey("widget_name"), it).apply()
                                        updateWidget()
                                    },
                                    label = { Text("Display Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // File Selection & History Section
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (selectedUri != null) {
                                    Text("Selected File: $selectedUri", style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                Button(onClick = { launcher.launch(arrayOf("*/*")) }) {
                                    Text(if (selectedUri == null) "Select .md File" else "Change File")
                                }

                                if (recentFiles.isNotEmpty()) {
                                    Divider(modifier = Modifier.padding(vertical = 12.dp))
                                    Text("Recent Files (Auto-pruned if deleted)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.Start))
                                    Spacer(modifier = Modifier.height(8.dp))

                                    recentFiles.forEach { uriStr ->
                                        val isCurrent = uriStr == selectedUri
                                        ElevatedCard(
                                            onClick = { selectFile(Uri.parse(uriStr)) },
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            colors = CardDefaults.elevatedCardColors(
                                                containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = uriStr,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isCurrent) {
                                                    Text("Active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Header Action Buttons & Symbols
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Header Actions & Custom Symbols", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Show Add Button ($symAdd)", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = showAdd,
                                        onCheckedChange = {
                                            showAdd = it
                                            sharedPrefs.edit().putBoolean(prefKey("show_add"), it).apply()
                                            updateWidget()
                                        }
                                    )
                                }
                                Divider(modifier = Modifier.padding(vertical = 4.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Show Refresh Button ($symRefresh)", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = showRefresh,
                                        onCheckedChange = {
                                            showRefresh = it
                                            sharedPrefs.edit().putBoolean(prefKey("show_refresh"), it).apply()
                                            updateWidget()
                                        }
                                    )
                                }
                                Divider(modifier = Modifier.padding(vertical = 4.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Show Open Editor Button ($symOpen)", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = showOpen,
                                        onCheckedChange = {
                                            showOpen = it
                                            sharedPrefs.edit().putBoolean(prefKey("show_open"), it).apply()
                                            updateWidget()
                                        }
                                    )
                                }

                                Divider(modifier = Modifier.padding(vertical = 8.dp))
                                Text("Custom Action Symbols:", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    OutlinedTextField(
                                        value = symAdd,
                                        onValueChange = { symAdd = it; sharedPrefs.edit().putString(prefKey("sym_add"), it).apply(); updateWidget() },
                                        label = { Text("Add") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = symRefresh,
                                        onValueChange = { symRefresh = it; sharedPrefs.edit().putString(prefKey("sym_refresh"), it).apply(); updateWidget() },
                                        label = { Text("Refresh") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = symOpen,
                                        onValueChange = { symOpen = it; sharedPrefs.edit().putString(prefKey("sym_open"), it).apply(); updateWidget() },
                                        label = { Text("Open") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = symSettings,
                                        onValueChange = { symSettings = it; sharedPrefs.edit().putString(prefKey("sym_settings"), it).apply(); updateWidget() },
                                        label = { Text("Setup") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Task Options & Selection Addition
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Task & Text Selection Options", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Instant Add from Text Selection (no dialog)", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = instantProcessText,
                                        onCheckedChange = { 
                                            instantProcessText = it
                                            sharedPrefs.edit().putBoolean("instant_process_text", it).apply()
                                        }
                                    )
                                }
                                Divider(modifier = Modifier.padding(vertical = 4.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Show Completed Tasks", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = showCompleted,
                                        onCheckedChange = { 
                                            showCompleted = it
                                            sharedPrefs.edit().putBoolean(prefKey("show_completed"), it).apply()
                                            updateWidget()
                                        }
                                    )
                                }
                                
                                if (showCompleted) {
                                    Divider(modifier = Modifier.padding(vertical = 4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Move Completed Tasks to Bottom", modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = moveCompletedBottom,
                                            onCheckedChange = { 
                                                moveCompletedBottom = it
                                                sharedPrefs.edit().putBoolean(prefKey("move_completed_bottom"), it).apply()
                                                updateWidget()
                                            }
                                        )
                                    }
                                }

                                Divider(modifier = Modifier.padding(vertical = 4.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Strikethrough Completed Tasks", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = strikethroughCompleted,
                                        onCheckedChange = { 
                                            strikethroughCompleted = it
                                            sharedPrefs.edit().putBoolean(prefKey("strikethrough_completed"), it).apply()
                                            updateWidget()
                                        }
                                    )
                                }

                                Divider(modifier = Modifier.padding(vertical = 4.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Show Section Headers (#)", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = showHeaders,
                                        onCheckedChange = { 
                                            showHeaders = it
                                            sharedPrefs.edit().putBoolean(prefKey("show_headers"), it).apply()
                                            updateWidget()
                                        }
                                    )
                                }
                            }
                        }

                        // Widget Appearance, Fonts & Checkbox Styles
                        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Appearance, Fonts & Styles", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))

                                Text("Corner Radius: ${cornerRadiusDp.toInt()}dp", style = MaterialTheme.typography.bodyMedium)
                                Slider(
                                    value = cornerRadiusDp,
                                    onValueChange = {
                                        cornerRadiusDp = it
                                        sharedPrefs.edit().putInt(prefKey("widget_corner_radius"), it.toInt()).apply()
                                        updateWidget()
                                    },
                                    valueRange = 0f..32f
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Text("Font Size: ${fontSizeSp.toInt()}sp", style = MaterialTheme.typography.bodyMedium)
                                Slider(
                                    value = fontSizeSp,
                                    onValueChange = {
                                        fontSizeSp = it
                                        sharedPrefs.edit().putInt(prefKey("widget_font_size"), it.toInt()).apply()
                                        updateWidget()
                                    },
                                    valueRange = 10f..24f
                                )

                                Divider(modifier = Modifier.padding(vertical = 8.dp))

                                Text("Font Family:", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                                    mapOf("sans-serif" to "Sans-Serif", "serif" to "Serif", "monospace" to "Monospace").forEach { (key, label) ->
                                        FilterChip(
                                            selected = fontFamilyStr == key,
                                            onClick = {
                                                fontFamilyStr = key
                                                sharedPrefs.edit().putString(prefKey("widget_font_family"), key).apply()
                                                updateWidget()
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }

                                Divider(modifier = Modifier.padding(vertical = 8.dp))

                                Text("Checkbox / Bullet Style:", style = MaterialTheme.typography.labelLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                                    listOf(
                                        "standard" to "☑ Check",
                                        "circle" to "● Circle",
                                        "star" to "★ Star",
                                        "heart" to "♥ Heart",
                                        "square" to "■ Square"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = checkboxStyle == key,
                                            onClick = {
                                                checkboxStyle = key
                                                sharedPrefs.edit().putString(prefKey("checkbox_style"), key).apply()
                                                updateWidget()
                                            },
                                            label = { Text(label, style = MaterialTheme.typography.bodySmall) }
                                        )
                                    }
                                }

                                Divider(modifier = Modifier.padding(vertical = 8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Use System Theme", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = useSystemTheme,
                                        onCheckedChange = { 
                                            useSystemTheme = it
                                            sharedPrefs.edit().putBoolean(prefKey("use_system_theme"), it).apply()
                                            updateWidget()
                                        }
                                    )
                                }
                                
                                if (!useSystemTheme) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    
                                    val saveHex = { key: String, hex: String ->
                                        sharedPrefs.edit().putString(prefKey(key), hex).apply()
                                        updateWidget()
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Color Palette", style = MaterialTheme.typography.titleSmall)
                                        TextButton(onClick = { showEditPaletteDialog = true }) {
                                            Text("Customize Palette")
                                        }
                                    }

                                    ColorPickerSetting(
                                        title = "Background Color",
                                        currentHex = bgHex,
                                        paletteColors = paletteColors,
                                        onColorChanged = { bgHex = it; saveHex("widget_bg_hex", it) },
                                        onEditPaletteRequest = { showEditPaletteDialog = true }
                                    )
                                    Divider(modifier = Modifier.padding(vertical = 8.dp))
                                    
                                    ColorPickerSetting(
                                        title = "Text Color",
                                        currentHex = textHex,
                                        paletteColors = paletteColors,
                                        onColorChanged = { textHex = it; saveHex("widget_text_hex", it) },
                                        onEditPaletteRequest = { showEditPaletteDialog = true }
                                    )
                                    Divider(modifier = Modifier.padding(vertical = 8.dp))
                                    
                                    ColorPickerSetting(
                                        title = "Checkbox Color",
                                        currentHex = checkHex,
                                        paletteColors = paletteColors,
                                        onColorChanged = { checkHex = it; saveHex("widget_check_hex", it) },
                                        onEditPaletteRequest = { showEditPaletteDialog = true }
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

                    if (showEditPaletteDialog) {
                        EditPaletteDialog(
                            currentPalette = paletteColors,
                            onDismiss = { showEditPaletteDialog = false },
                            onSave = { updatedList ->
                                paletteColors = updatedList
                                savePalette(sharedPrefs, updatedList)
                                showEditPaletteDialog = false
                            },
                            onReset = {
                                paletteColors = DEFAULT_PALETTE
                                savePalette(sharedPrefs, DEFAULT_PALETTE)
                                showEditPaletteDialog = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HsvSpectrumPicker(
    currentHex: String,
    onColorSelected: (String) -> Unit
) {
    var colorInt = android.graphics.Color.DKGRAY
    try { colorInt = android.graphics.Color.parseColor(currentHex) } catch (e: Exception) {}
    
    val hsv = remember(currentHex) {
        val array = FloatArray(3)
        android.graphics.Color.colorToHSV(colorInt, array)
        array
    }

    var hue by remember(currentHex) { mutableFloatStateOf(hsv[0]) }
    var saturation by remember(currentHex) { mutableFloatStateOf(hsv[1]) }
    var value by remember(currentHex) { mutableFloatStateOf(hsv[2]) }
    var alpha by remember(currentHex) { mutableFloatStateOf(android.graphics.Color.alpha(colorInt) / 255f) }

    val updateColor = { h: Float, s: Float, v: Float, a: Float ->
        val argb = android.graphics.Color.HSVToColor((a * 255).toInt(), floatArrayOf(h, s, v))
        onColorSelected(String.format("#%08X", argb))
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("Hue Spectrum (${hue.toInt()}°)", style = MaterialTheme.typography.labelSmall)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
        )
        Slider(
            value = hue,
            onValueChange = { h ->
                hue = h
                updateColor(hue, saturation, value, alpha)
            },
            valueRange = 0f..360f,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Saturation: ${(saturation * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = saturation,
                    onValueChange = { s ->
                        saturation = s
                        updateColor(hue, saturation, value, alpha)
                    },
                    valueRange = 0f..1f
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Brightness: ${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = value,
                    onValueChange = { v ->
                        value = v
                        updateColor(hue, saturation, value, alpha)
                    },
                    valueRange = 0f..1f
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColorPickerSetting(
    title: String,
    currentHex: String,
    paletteColors: List<String>,
    onColorChanged: (String) -> Unit,
    onEditPaletteRequest: () -> Unit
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
            paletteColors.forEach { hexStr ->
                var presetInt = android.graphics.Color.DKGRAY
                try { presetInt = android.graphics.Color.parseColor(hexStr) } catch (e: Exception) {}
                val composeColor = Color(presetInt)
                
                val isSelected = baseColor == android.graphics.Color.rgb(
                    android.graphics.Color.red(presetInt),
                    android.graphics.Color.green(presetInt),
                    android.graphics.Color.blue(presetInt)
                )
                
                Surface(
                    modifier = Modifier
                        .size(32.dp)
                        .combinedClickable(
                            onClick = {
                                val newColorInt = android.graphics.Color.argb(
                                    (alpha * 255).toInt(),
                                    android.graphics.Color.red(presetInt),
                                    android.graphics.Color.green(presetInt),
                                    android.graphics.Color.blue(presetInt)
                                )
                                onColorChanged(String.format("#%08X", newColorInt))
                            },
                            onLongClick = onEditPaletteRequest
                        ),
                    shape = CircleShape,
                    color = composeColor,
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, Color.Gray)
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

@Composable
fun EditPaletteDialog(
    currentPalette: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
    onReset: () -> Unit
) {
    val paletteList = remember { mutableStateListOf(*currentPalette.toTypedArray()) }
    var selectedIndex by remember { mutableStateOf(0) }
    var hexInput by remember(selectedIndex, paletteList[selectedIndex]) { mutableStateOf(paletteList[selectedIndex]) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Palette & HSV Spectrum") },
        text = {
            Column {
                Text("Select a color circle to modify:", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    paletteList.forEachIndexed { index, hexStr ->
                        var parsedInt = android.graphics.Color.DKGRAY
                        try { parsedInt = android.graphics.Color.parseColor(hexStr) } catch (e: Exception) {}

                        Surface(
                            modifier = Modifier.size(32.dp),
                            shape = CircleShape,
                            color = Color(parsedInt),
                            border = if (index == selectedIndex) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, Color.Gray),
                            onClick = {
                                selectedIndex = index
                                hexInput = paletteList[index]
                            }
                        ) {}
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                HsvSpectrumPicker(
                    currentHex = hexInput,
                    onColorSelected = { newHex ->
                        hexInput = newHex
                        paletteList[selectedIndex] = newHex
                    }
                )

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { input ->
                        hexInput = input
                        try {
                            android.graphics.Color.parseColor(input)
                            paletteList[selectedIndex] = input
                        } catch (e: Exception) {}
                    },
                    label = { Text("Circle #${selectedIndex + 1} HEX (#AARRGGBB or #RRGGBB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(
                    onClick = onReset,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text("Reset to Defaults", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(paletteList.toList()) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
