package com.spacebagel.mdwidget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.text.TextDecoration
import androidx.glance.text.FontWeight
import androidx.glance.text.FontFamily
import androidx.glance.color.ColorProvider
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.currentState
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader

class MdWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MdWidget()
}

class MdWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val toggleCount = prefs[longPreferencesKey("toggle_count")] ?: 0L
            
            val appWidgetId = try {
                GlanceAppWidgetManager(context).getAppWidgetId(id)
            } catch (e: Exception) {
                AppWidgetManager.INVALID_APPWIDGET_ID
            }

            var items by androidx.compose.runtime.remember(toggleCount) { 
                androidx.compose.runtime.mutableStateOf(emptyList<MarkdownItem>()) 
            }
            var error by androidx.compose.runtime.remember(toggleCount) {
                androidx.compose.runtime.mutableStateOf<String?>(null)
            }

            var widgetName by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("MdWidget") }
            var fileUriString by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf<String?>(null) }
            
            var showAdd by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }
            var showRefresh by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }
            var showOpen by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }

            var symAdd by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("+") }
            var symRefresh by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("↻") }
            var symOpen by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("📖") }
            var symSettings by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("⋯") }

            var showCompleted by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }
            var moveCompletedBottom by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(false) }
            var showHeaders by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }
            var strikethroughCompleted by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }
            var cornerRadiusDp by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(16) }
            var fontSizeSp by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(14) }

            var fontFamilyStr by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("sans-serif") }
            var checkboxStyle by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("standard") }
            var symChecked by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("✔") }
            var symUnchecked by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf("▫") }

            var useSystemTheme by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }
            var widgetColor by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(android.graphics.Color.parseColor("#FF444444")) }
            var widgetTextColor by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(android.graphics.Color.WHITE) }
            var widgetCheckColor by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(android.graphics.Color.parseColor("#FF6200EE")) }

            androidx.compose.runtime.LaunchedEffect(toggleCount) {
                val sharedPrefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
                error = sharedPrefs.getString("last_error", null)

                // Per-widget binding with global fallback
                widgetName = sharedPrefs.getString("widget_name_$appWidgetId", null)
                    ?: sharedPrefs.getString("widget_name", "MdWidget") ?: "MdWidget"
                
                fileUriString = sharedPrefs.getString("file_uri_$appWidgetId", null)
                    ?: sharedPrefs.getString("file_uri", null)

                showAdd = sharedPrefs.getBoolean("show_add_$appWidgetId", sharedPrefs.getBoolean("show_add", true))
                showRefresh = sharedPrefs.getBoolean("show_refresh_$appWidgetId", sharedPrefs.getBoolean("show_refresh", true))
                showOpen = sharedPrefs.getBoolean("show_open_$appWidgetId", sharedPrefs.getBoolean("show_open", true))

                symAdd = sharedPrefs.getString("sym_add_$appWidgetId", null) ?: sharedPrefs.getString("sym_add", "+") ?: "+"
                symRefresh = sharedPrefs.getString("sym_refresh_$appWidgetId", null) ?: sharedPrefs.getString("sym_refresh", "↻") ?: "↻"
                symOpen = sharedPrefs.getString("sym_open_$appWidgetId", null) ?: sharedPrefs.getString("sym_open", "📖") ?: "📖"
                symSettings = sharedPrefs.getString("sym_settings_$appWidgetId", null) ?: sharedPrefs.getString("sym_settings", "⋯") ?: "⋯"

                showCompleted = sharedPrefs.getBoolean("show_completed_$appWidgetId", sharedPrefs.getBoolean("show_completed", true))
                moveCompletedBottom = sharedPrefs.getBoolean("move_completed_bottom_$appWidgetId", sharedPrefs.getBoolean("move_completed_bottom", false))
                showHeaders = sharedPrefs.getBoolean("show_headers_$appWidgetId", sharedPrefs.getBoolean("show_headers", true))
                strikethroughCompleted = sharedPrefs.getBoolean("strikethrough_completed_$appWidgetId", sharedPrefs.getBoolean("strikethrough_completed", true))
                cornerRadiusDp = sharedPrefs.getInt("widget_corner_radius_$appWidgetId", sharedPrefs.getInt("widget_corner_radius", 16))
                fontSizeSp = sharedPrefs.getInt("widget_font_size_$appWidgetId", sharedPrefs.getInt("widget_font_size", 14))
                
                fontFamilyStr = sharedPrefs.getString("widget_font_family_$appWidgetId", null) ?: sharedPrefs.getString("widget_font_family", "sans-serif") ?: "sans-serif"
                checkboxStyle = sharedPrefs.getString("checkbox_style_$appWidgetId", null) ?: sharedPrefs.getString("checkbox_style", "standard") ?: "standard"
                symChecked = sharedPrefs.getString("sym_checked_$appWidgetId", null) ?: sharedPrefs.getString("sym_checked", "✔") ?: "✔"
                symUnchecked = sharedPrefs.getString("sym_unchecked_$appWidgetId", null) ?: sharedPrefs.getString("sym_unchecked", "▫") ?: "▫"

                useSystemTheme = sharedPrefs.getBoolean("use_system_theme_$appWidgetId", sharedPrefs.getBoolean("use_system_theme", true))
                widgetColor = sharedPrefs.getInt("widget_color_$appWidgetId", sharedPrefs.getInt("widget_color", android.graphics.Color.DKGRAY))
                
                try {
                    val hex = sharedPrefs.getString("widget_text_hex_$appWidgetId", null) ?: sharedPrefs.getString("widget_text_hex", "#FFFFFFFF")
                    widgetTextColor = android.graphics.Color.parseColor(hex)
                } catch (e: Exception) { widgetTextColor = android.graphics.Color.WHITE }
                
                try {
                    val hex = sharedPrefs.getString("widget_check_hex_$appWidgetId", null) ?: sharedPrefs.getString("widget_check_hex", "#FF6200EE")
                    widgetCheckColor = android.graphics.Color.parseColor(hex)
                } catch (e: Exception) { widgetCheckColor = android.graphics.Color.parseColor("#FF6200EE") }
                
                val bgHex = sharedPrefs.getString("widget_bg_hex_$appWidgetId", null) ?: sharedPrefs.getString("widget_bg_hex", null)
                if (bgHex != null) {
                    try {
                        widgetColor = android.graphics.Color.parseColor(bgHex)
                    } catch (e: Exception) {}
                }
                
                if (fileUriString != null) {
                    try {
                        val uri = Uri.parse(fileUriString)
                        val inputStream = context.contentResolver.openInputStream(uri)
                        val content = inputStream?.use { InputStreamReader(it).readText() } ?: ""
                        items = MarkdownParser.parseItems(content)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            val glanceFontFamily = when (fontFamilyStr) {
                "serif" -> FontFamily.Serif
                "monospace" -> FontFamily.Monospace
                else -> FontFamily.SansSerif
            }

            // Filter & Reorder items based on preferences
            val filteredItems = items.filter { item ->
                when (item) {
                    is MarkdownItem.Header -> showHeaders
                    is MarkdownItem.Task -> showCompleted || !item.task.isChecked
                }
            }

            val finalItems = if (moveCompletedBottom) {
                val (uncheckedOrHeaders, checkedTasks) = filteredItems.partition { item ->
                    item is MarkdownItem.Header || (item is MarkdownItem.Task && !item.task.isChecked)
                }
                uncheckedOrHeaders + checkedTasks
            } else {
                filteredItems
            }

            GlanceTheme {
                WidgetContent(
                    appWidgetId = appWidgetId,
                    widgetName = widgetName,
                    fileUriString = fileUriString,
                    showAdd = showAdd,
                    showRefresh = showRefresh,
                    showOpen = showOpen,
                    symAdd = symAdd,
                    symRefresh = symRefresh,
                    symOpen = symOpen,
                    symSettings = symSettings,
                    items = finalItems, 
                    error = error,
                    useSystemTheme = useSystemTheme,
                    widgetColor = widgetColor,
                    widgetTextColor = widgetTextColor,
                    widgetCheckColor = widgetCheckColor,
                    strikethroughCompleted = strikethroughCompleted,
                    cornerRadiusDp = cornerRadiusDp,
                    fontSizeSp = fontSizeSp,
                    glanceFontFamily = glanceFontFamily,
                    checkboxStyle = checkboxStyle,
                    symChecked = symChecked,
                    symUnchecked = symUnchecked
                )
            }
        }
    }
}

@Composable
fun WidgetContent(
    appWidgetId: Int,
    widgetName: String,
    fileUriString: String?,
    showAdd: Boolean,
    showRefresh: Boolean,
    showOpen: Boolean,
    symAdd: String,
    symRefresh: String,
    symOpen: String,
    symSettings: String,
    items: List<MarkdownItem>,
    error: String?,
    useSystemTheme: Boolean,
    widgetColor: Int,
    widgetTextColor: Int,
    widgetCheckColor: Int,
    strikethroughCompleted: Boolean,
    cornerRadiusDp: Int,
    fontSizeSp: Int,
    glanceFontFamily: FontFamily,
    checkboxStyle: String,
    symChecked: String,
    symUnchecked: String
) {
    val context = androidx.glance.LocalContext.current
    val backgroundModifier = if (useSystemTheme) {
        GlanceModifier.background(GlanceTheme.colors.background).appWidgetBackground()
    } else {
        val c = androidx.compose.ui.graphics.Color(widgetColor)
        GlanceModifier.background(ColorProvider(day = c, night = c)).appWidgetBackground()
    }

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .then(backgroundModifier)
            .cornerRadius(cornerRadiusDp.dp)
            .padding(8.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.End
        ) {
            val c = androidx.compose.ui.graphics.Color(widgetTextColor)
            
            Text(
                text = widgetName,
                style = TextStyle(
                    color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c),
                    fontWeight = FontWeight.Bold,
                    fontSize = androidx.compose.ui.unit.TextUnit((fontSizeSp + 1).toFloat(), androidx.compose.ui.unit.TextUnitType.Sp),
                    fontFamily = glanceFontFamily
                ),
                modifier = GlanceModifier.defaultWeight().padding(start = 4.dp)
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showAdd) {
                    val addIntent = Intent(context, AddTaskActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    }
                    Text(
                        text = symAdd,
                        style = TextStyle(
                            color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c),
                            fontFamily = glanceFontFamily
                        ),
                        modifier = GlanceModifier.clickable(actionStartActivity(addIntent)).padding(horizontal = 6.dp)
                    )
                }
                if (showRefresh) {
                    Text(
                        text = symRefresh,
                        style = TextStyle(
                            color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c),
                            fontFamily = glanceFontFamily
                        ),
                        modifier = GlanceModifier.clickable(actionRunCallback<RefreshWidgetAction>()).padding(horizontal = 6.dp)
                    )
                }
                if (showOpen && fileUriString != null) {
                    val openIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(fileUriString), "text/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    Text(
                        text = symOpen,
                        style = TextStyle(
                            color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c),
                            fontFamily = glanceFontFamily
                        ),
                        modifier = GlanceModifier.clickable(actionStartActivity(openIntent)).padding(horizontal = 6.dp)
                    )
                }
                val settingsIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                Text(
                    text = symSettings,
                    style = TextStyle(
                        color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c),
                        fontFamily = glanceFontFamily
                    ),
                    modifier = GlanceModifier.clickable(actionStartActivity(settingsIntent)).padding(start = 6.dp)
                )
            }
        }
        
        if (items.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val c = androidx.compose.ui.graphics.Color(widgetTextColor)
                Text(
                    text = error ?: "No tasks found or file not selected.",
                    style = TextStyle(
                        color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c),
                        fontFamily = glanceFontFamily
                    )
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(items) { item ->
                    when (item) {
                        is MarkdownItem.Header -> HeaderRow(
                            header = item,
                            useSystemTheme = useSystemTheme,
                            widgetTextColor = widgetTextColor,
                            fontSizeSp = fontSizeSp,
                            glanceFontFamily = glanceFontFamily
                        )
                        is MarkdownItem.Task -> TaskRow(
                            appWidgetId = appWidgetId,
                            task = item.task,
                            useSystemTheme = useSystemTheme,
                            widgetTextColor = widgetTextColor,
                            widgetCheckColor = widgetCheckColor,
                            strikethroughCompleted = strikethroughCompleted,
                            fontSizeSp = fontSizeSp,
                            glanceFontFamily = glanceFontFamily,
                            checkboxStyle = checkboxStyle,
                            symChecked = symChecked,
                            symUnchecked = symUnchecked
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeaderRow(
    header: MarkdownItem.Header,
    useSystemTheme: Boolean,
    widgetTextColor: Int,
    fontSizeSp: Int,
    glanceFontFamily: FontFamily
) {
    val tc = androidx.compose.ui.graphics.Color(widgetTextColor)
    val headerFontSize = (fontSizeSp + 3).toFloat()
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = header.text,
            style = TextStyle(
                color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = tc, night = tc),
                fontWeight = FontWeight.Bold,
                fontSize = androidx.compose.ui.unit.TextUnit(headerFontSize, androidx.compose.ui.unit.TextUnitType.Sp),
                fontFamily = glanceFontFamily
            )
        )
    }
}

@Composable
fun TaskRow(
    appWidgetId: Int,
    task: MarkdownTask,
    useSystemTheme: Boolean,
    widgetTextColor: Int,
    widgetCheckColor: Int,
    strikethroughCompleted: Boolean,
    fontSizeSp: Int,
    glanceFontFamily: FontFamily,
    checkboxStyle: String,
    symChecked: String,
    symUnchecked: String
) {
    val paddingLeft = (task.indentLevel * 8).dp
    
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(start = paddingLeft, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val action = actionRunCallback<ToggleTaskAction>(
            actionParametersOf(
                ToggleTaskAction.LineIndexKey to task.id,
                ToggleTaskAction.AppWidgetIdKey to appWidgetId
            )
        )
        
        if (checkboxStyle == "standard") {
            val checkboxColors = if (useSystemTheme) {
                androidx.glance.appwidget.CheckboxDefaults.colors()
            } else {
                val cc = androidx.compose.ui.graphics.Color(widgetCheckColor)
                val tc = androidx.compose.ui.graphics.Color(widgetTextColor)
                androidx.glance.appwidget.CheckboxDefaults.colors(
                    checkedColor = ColorProvider(day = cc, night = cc),
                    uncheckedColor = ColorProvider(day = tc, night = tc)
                )
            }

            CheckBox(
                checked = task.isChecked,
                onCheckedChange = action,
                colors = checkboxColors,
                modifier = GlanceModifier.padding(end = 8.dp)
            )
        } else {
            val symbolText = when (checkboxStyle) {
                "circle" -> if (task.isChecked) "●" else "○"
                "star" -> if (task.isChecked) "★" else "☆"
                "heart" -> if (task.isChecked) "♥" else "♡"
                "square" -> if (task.isChecked) "■" else "□"
                else -> if (task.isChecked) symChecked else symUnchecked
            }

            val cc = androidx.compose.ui.graphics.Color(widgetCheckColor)
            val tc = androidx.compose.ui.graphics.Color(widgetTextColor)
            val bulletColor = if (useSystemTheme) {
                GlanceTheme.colors.primary
            } else {
                if (task.isChecked) ColorProvider(day = cc, night = cc) else ColorProvider(day = tc, night = tc)
            }

            Text(
                text = symbolText,
                style = TextStyle(
                    color = bulletColor,
                    fontSize = androidx.compose.ui.unit.TextUnit((fontSizeSp + 1).toFloat(), androidx.compose.ui.unit.TextUnitType.Sp),
                    fontFamily = glanceFontFamily
                ),
                modifier = GlanceModifier.clickable(action).padding(end = 8.dp)
            )
        }
        
        val tc = androidx.compose.ui.graphics.Color(widgetTextColor)
        val editIntent = Intent(androidx.glance.LocalContext.current, EditTaskActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra("line_index", task.id)
            putExtra("task_text", task.text)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }

        Text(
            text = task.text,
            style = TextStyle(
                color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = tc, night = tc),
                textDecoration = if (task.isChecked && strikethroughCompleted) TextDecoration.LineThrough else TextDecoration.None,
                fontSize = androidx.compose.ui.unit.TextUnit(fontSizeSp.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp),
                fontFamily = glanceFontFamily
            ),
            modifier = GlanceModifier.clickable(actionStartActivity(editIntent))
        )
    }
}

class ToggleTaskAction : ActionCallback {
    companion object {
        val LineIndexKey = ActionParameters.Key<Int>("lineIndex")
        val AppWidgetIdKey = ActionParameters.Key<Int>("appWidgetId")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val lineIndex = parameters[LineIndexKey] ?: return
        val appWidgetId = parameters[AppWidgetIdKey] ?: AppWidgetManager.INVALID_APPWIDGET_ID
        
        withContext(Dispatchers.IO) {
            val sharedPrefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
            val uriString = sharedPrefs.getString("file_uri_$appWidgetId", null)
                ?: sharedPrefs.getString("file_uri", null) ?: return@withContext
            val uri = Uri.parse(uriString)
            
            try {
                // 1. Read current content
                val content = context.contentResolver.openInputStream(uri)?.use { 
                    InputStreamReader(it).readText() 
                } ?: return@withContext
                
                // 2. Modify content
                val updatedContent = MarkdownParser.toggleTaskInContent(content, lineIndex)
                
                // 3. Write back
                context.contentResolver.openOutputStream(uri, "w")?.use {
                    it.write(updatedContent.toByteArray())
                }
                
                sharedPrefs.edit().remove("last_error").apply()
                
                // 4. Update state to trigger recomposition
                updateAppWidgetState(context, glanceId) { prefs ->
                    val current = prefs[longPreferencesKey("toggle_count")] ?: 0L
                    prefs[longPreferencesKey("toggle_count")] = current + 1
                }
                MdWidget().update(context, glanceId)
                
            } catch (e: Exception) {
                e.printStackTrace()
                sharedPrefs.edit().putString("last_error", e.toString()).apply()
                updateAppWidgetState(context, glanceId) { prefs ->
                    val current = prefs[longPreferencesKey("toggle_count")] ?: 0L
                    prefs[longPreferencesKey("toggle_count")] = current + 1
                }
                MdWidget().update(context, glanceId)
            }
        }
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, glanceId) { prefs ->
            val current = prefs[longPreferencesKey("toggle_count")] ?: 0L
            prefs[longPreferencesKey("toggle_count")] = current + 1
        }
        MdWidget().update(context, glanceId)
    }
}
