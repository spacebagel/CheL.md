package com.spacebagel.mdwidget

import android.content.Context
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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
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
            // Read state to trigger recomposition when it changes
            val prefs = currentState<Preferences>()
            val toggleCount = prefs[longPreferencesKey("toggle_count")] ?: 0L
            
            // Reload tasks whenever toggleCount changes or initially
            var tasks by androidx.compose.runtime.remember(toggleCount) { 
                androidx.compose.runtime.mutableStateOf(emptyList<MarkdownTask>()) 
            }
            var error by androidx.compose.runtime.remember(toggleCount) {
                androidx.compose.runtime.mutableStateOf<String?>(null)
            }

            var useSystemTheme by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(true) }
            var widgetColor by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(android.graphics.Color.parseColor("#FF444444")) }
            var widgetTextColor by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(android.graphics.Color.WHITE) }
            var widgetCheckColor by androidx.compose.runtime.remember(toggleCount) { androidx.compose.runtime.mutableStateOf(android.graphics.Color.parseColor("#FF6200EE")) }

            androidx.compose.runtime.LaunchedEffect(toggleCount) {
                val sharedPrefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
                error = sharedPrefs.getString("last_error", null)
                useSystemTheme = sharedPrefs.getBoolean("use_system_theme", true)
                widgetColor = sharedPrefs.getInt("widget_color", android.graphics.Color.DKGRAY)
                
                try {
                    widgetTextColor = android.graphics.Color.parseColor(sharedPrefs.getString("widget_text_hex", "#FFFFFFFF"))
                } catch (e: Exception) { widgetTextColor = android.graphics.Color.WHITE }
                
                try {
                    widgetCheckColor = android.graphics.Color.parseColor(sharedPrefs.getString("widget_check_hex", "#FF6200EE"))
                } catch (e: Exception) { widgetCheckColor = android.graphics.Color.parseColor("#FF6200EE") }
                
                val bgHex = sharedPrefs.getString("widget_bg_hex", null)
                if (bgHex != null) {
                    try {
                        widgetColor = android.graphics.Color.parseColor(bgHex)
                        // The alpha channel is already included in bgHex!
                    } catch (e: Exception) {}
                }
                
                val uriString = sharedPrefs.getString("file_uri", null)
                if (uriString != null) {
                    try {
                        val uri = Uri.parse(uriString)
                        val inputStream = context.contentResolver.openInputStream(uri)
                        val content = inputStream?.use { InputStreamReader(it).readText() } ?: ""
                        tasks = MarkdownParser.parseTasks(content)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            GlanceTheme {
                WidgetContent(
                    tasks = tasks, 
                    error = error,
                    useSystemTheme = useSystemTheme,
                    widgetColor = widgetColor,
                    widgetTextColor = widgetTextColor,
                    widgetCheckColor = widgetCheckColor
                )
            }
        }
    }

    // loadAndParseTasks is now inlined in LaunchedEffect
}

@Composable
fun WidgetContent(tasks: List<MarkdownTask>, error: String?, useSystemTheme: Boolean, widgetColor: Int, widgetTextColor: Int, widgetCheckColor: Int) {
    val backgroundModifier = if (useSystemTheme) {
        GlanceModifier.background(GlanceTheme.colors.background).appWidgetBackground()
    } else {
        val c = androidx.compose.ui.graphics.Color(widgetColor)
        GlanceModifier.background(ColorProvider(day = c, night = c)).appWidgetBackground()
    }

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .then(backgroundModifier)
            .padding(8.dp)
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.End) {
            val c = androidx.compose.ui.graphics.Color(widgetTextColor)
            Text(
                text = "↻",
                style = TextStyle(color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c)),
                modifier = GlanceModifier.clickable(androidx.glance.appwidget.action.actionRunCallback<RefreshWidgetAction>()).padding(end = 16.dp)
            )
            Text(
                text = "⋯",
                style = TextStyle(color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c)),
                modifier = GlanceModifier.clickable(androidx.glance.appwidget.action.actionStartActivity(
                    android.content.Intent(androidx.glance.LocalContext.current, MainActivity::class.java)
                ))
            )
        }
        
        if (tasks.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val c = androidx.compose.ui.graphics.Color(widgetTextColor)
                Text(
                    text = error ?: "No tasks found or file not selected.",
                    style = TextStyle(color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = c, night = c))
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(tasks) { task ->
                    TaskRow(
                        task = task,
                        useSystemTheme = useSystemTheme,
                        widgetTextColor = widgetTextColor,
                        widgetCheckColor = widgetCheckColor
                    )
                }
            }
        }
    }
}

@Composable
fun TaskRow(task: MarkdownTask, useSystemTheme: Boolean, widgetTextColor: Int, widgetCheckColor: Int) {
    val paddingLeft = (task.indentLevel * 8).dp
    
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(start = paddingLeft, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val action = actionRunCallback<ToggleTaskAction>(
            actionParametersOf(ToggleTaskAction.LineIndexKey to task.id)
        )
        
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
        
        val tc = androidx.compose.ui.graphics.Color(widgetTextColor)
        Text(
            text = task.text,
            style = TextStyle(color = if (useSystemTheme) GlanceTheme.colors.onBackground else ColorProvider(day = tc, night = tc))
        )
    }
}

class ToggleTaskAction : ActionCallback {
    companion object {
        val LineIndexKey = ActionParameters.Key<Int>("lineIndex")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val lineIndex = parameters[LineIndexKey] ?: return
        
        withContext(Dispatchers.IO) {
            val sharedPrefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
            val uriString = sharedPrefs.getString("file_uri", null) ?: return@withContext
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
        androidx.glance.appwidget.state.updateAppWidgetState(context, glanceId) { prefs ->
            val current = prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] ?: 0L
            prefs[androidx.datastore.preferences.core.longPreferencesKey("toggle_count")] = current + 1
        }
        MdWidget().update(context, glanceId)
    }
}
