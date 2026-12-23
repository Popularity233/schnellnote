package cn.benji.checklist

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val NEXT_PAGE = "cn.benji.checklist.WIDGET_NEXT"
private const val NO_NOTE = Long.MIN_VALUE
private const val WIDGET_ID = AppWidgetManager.EXTRA_APPWIDGET_ID
private const val PENDING_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
private fun Context.widgetPrefs() = getSharedPreferences("widget_selection", Context.MODE_PRIVATE)
private fun AppWidgetManager.widgetIds(context: Context) =
    getAppWidgetIds(ComponentName(context, ChecklistWidget::class.java))

// A missing, ambiguous or lock-screen category gets progress only. In particular,
// private text is never embedded in hidden views on these surfaces.
private fun Bundle.isHome() =
    getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, 0) ==
        AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN

class ChecklistWidget : AppWidgetProvider() {
    companion object {
        /** Called on the app's IO worker after note changes. */
        @Synchronized
        fun refresh(context: Context) {
            val app = context.applicationContext
            if (!app.packageManager.hasSystemFeature(PackageManager.FEATURE_APP_WIDGETS)) return
            val manager = AppWidgetManager.getInstance(app)
            val ids = try {
                manager.widgetIds(app)
            } catch (_: RuntimeException) {
                // A stopped or unavailable widget host must not interrupt saving a note.
                return
            }
            if (ids.isEmpty()) return
            val prefs = app.widgetPrefs()
            val chosen = ids.associateWith { prefs.getLong("note_$it", NO_NOTE) }
            val notes = try {
                if (chosen.values.all { it == NO_NOTE }) emptyMap() else
                    Store.db(app).dao().notes().associateBy { it.id }
            } catch (_: Exception) {
                // Clear stale details from the host rather than leave private data visible.
                Log.w("ChecklistWidget", "Cannot read widget data")
                emptyMap<Long, Note>()
            }
            for (id in ids) {
                try {
                    val selection = chosen.getValue(id)
                    val views = draw(app, id, manager.getAppWidgetOptions(id),
                        notes[selection], selection != NO_NOTE, prefs.getInt("page_$id", 0))
                    manager.updateAppWidget(id, views)
                } catch (_: RuntimeException) {
                    Log.w("ChecklistWidget", "Unable to update widget")
                }
            }
        }

        private fun draw(
            app: Context, id: Int, options: Bundle, note: Note?, hadSelection: Boolean, page: Int
        ): RemoteViews {
            val home = options.isHome()
            val views = RemoteViews(app.packageName, R.layout.widget_checklist)
            val open = Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (note != null) open.putExtra("noteId", note.id)
            val change = Intent(app, WidgetPickerActivity::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).putExtra(WIDGET_ID, id)
            views.setOnClickPendingIntent(R.id.widget_root,
                PendingIntent.getActivity(app, id, open, PENDING_FLAGS))
            views.setOnClickPendingIntent(R.id.widget_switch,
                PendingIntent.getActivity(app, id, change, PENDING_FLAGS))
            val title = when {
                !home -> app.getString(R.string.widget_private)
                note == null -> app.getString(R.string.widget_name)
                else -> note.title.take(100)
            }
            val done = note?.done ?: 0
            val total = note?.total ?: 0
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_count, if (note == null) "" else "$done/$total")
            views.setProgressBar(R.id.widget_progress, total.coerceAtLeast(1), done, false)
            views.removeAllViews(R.id.widget_rows)
            val items = if (home && note != null) note.items else emptyList()
            val showRows = items.isNotEmpty()
            views.setViewVisibility(R.id.widget_rows, if (showRows) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_hint, if (showRows) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.widget_next, View.GONE)
            if (!showRows) {
                val hint = when {
                    !home -> R.string.widget_hidden
                    note != null -> R.string.widget_no_items
                    hadSelection -> R.string.widget_removed
                    else -> R.string.widget_empty
                }
                views.setTextViewText(R.id.widget_hint, app.getString(hint))
                return views
            }
            // Use the smaller host-provided height, allowing for the header,
            // progress bar, padding and the system's preferred type size.
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
            val scale = app.resources.configuration.fontScale
            // Reserve space for the icon, margins, paging button and a readable name.
            // All pages share a row height so moving between pages never skips an item.
            val countWidth = width - 65 - (if (items.size > 1) 40 else 0) - (42 * scale)
            val stacked = items.any { item ->
                val text = item.progressText
                val estimatedWidth = text.length * 9 + text.count { it.code > 127 } * 5
                (text.length > 5 || item.unit.isNotEmpty()) && estimatedWidth * scale > countWidth
            }
            val rowHeight = ((if (stacked) 43 else 23) * scale).roundToInt().coerceAtLeast(
                if (stacked) 38 else 22)
            val rows = ((height - 61) / rowHeight).coerceIn(1, 8)
            val pages = (items.size + rows - 1) / rows
            val current = page.coerceIn(0, pages - 1)
            val first = current * rows
            for (item in items.subList(first, minOf(first + rows, items.size))) {
                val row = RemoteViews(app.packageName,
                    if (stacked) R.layout.widget_item_stacked else R.layout.widget_item)
                row.setTextViewText(R.id.widget_item_name, item.name.take(100))
                row.setTextViewText(R.id.widget_item_count, item.progressText)
                row.setContentDescription(R.id.widget_item_count, item.spokenProgress)
                row.setImageViewResource(R.id.widget_done,
                    if (item.done) R.drawable.widget_checked else R.drawable.widget_unchecked)
                row.setContentDescription(R.id.widget_done, app.getString(
                    if (item.done) R.string.widget_done else R.string.widget_pending))
                views.addView(R.id.widget_rows, row)
            }
            if (pages > 1) {
                val next = Intent(app, ChecklistWidget::class.java).setAction(NEXT_PAGE)
                    .putExtra(WIDGET_ID, id).putExtra("page", (current + 1) % pages)
                views.setViewVisibility(R.id.widget_next, View.VISIBLE)
                views.setContentDescription(R.id.widget_next, app.getString(R.string.widget_next, current + 1, pages))
                views.setOnClickPendingIntent(R.id.widget_next,
                    PendingIntent.getBroadcast(app, id, next, PENDING_FLAGS))
            }
            return views
        }
    }

    private fun requestUpdate(context: Context) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refresh(context)
            } finally {
                result.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != NEXT_PAGE) {
            super.onReceive(context, intent)
            return
        }
        val id = intent.getIntExtra(WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id !in AppWidgetManager.getInstance(context).widgetIds(context)) return
        context.widgetPrefs().edit().putInt("page_$id", intent.getIntExtra("page", 0)).apply()
        requestUpdate(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        requestUpdate(context)

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, options: Bundle
    ) = requestUpdate(context)

    override fun onDeleted(context: Context, ids: IntArray) {
        val editor = context.widgetPrefs().edit()
        for (id in ids) editor.remove("note_$id").remove("page_$id")
        editor.apply()
    }
}

/** Only accepts an ID already bound to our own provider. Never returns note data to the host. */
class WidgetPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val id = intent.getIntExtra(WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(WIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, result)
        val manager = AppWidgetManager.getInstance(this)
        if (id !in manager.widgetIds(this)) {
            finish()
            return
        }
        val metrics = resources.displayMetrics
        val pad = (20 * metrics.density).roundToInt()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad / 2)
        }
        panel.addView(TextView(this).apply {
            setText(R.string.widget_choose)
            textSize = 21f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        val hint = TextView(this).apply {
            setPadding(0, pad / 2, 0, pad / 2)
            setText(if (manager.getAppWidgetOptions(id).isHome()) R.string.widget_home_hint
                else R.string.widget_private_hint)
        }
        panel.addView(hint)
        val list = ListView(this).apply { choiceMode = ListView.CHOICE_MODE_SINGLE }
        panel.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1f))
        val buttons = LinearLayout(this).apply { gravity = Gravity.END }
        buttons.addView(Button(this).apply {
            setText(android.R.string.cancel)
            setOnClickListener { finish() }
        })
        panel.addView(buttons, MATCH_PARENT, WRAP_CONTENT)
        setContentView(panel)
        window.setLayout(minOf((metrics.widthPixels * .92f).roundToInt(), pad * 21), WRAP_CONTENT)
        val app = applicationContext
        val prefs = widgetPrefs()
        fun select(noteId: Long) {
            list.isEnabled = false
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    prefs.edit().putLong("note_$id", noteId).remove("page_$id").apply()
                    ChecklistWidget.refresh(app)
                }
                setResult(Activity.RESULT_OK, result)
                finish()
            }
        }
        lifecycleScope.launch {
            val notes = try {
                withContext(Dispatchers.IO) { Store.db(app).dao().notes() }
            } catch (_: Exception) {
                hint.setText(R.string.widget_read_error)
                return@launch
            }
            if (notes.isEmpty()) {
                hint.setText(R.string.widget_picker_empty)
                buttons.addView(Button(this@WidgetPickerActivity).apply {
                    setText(R.string.widget_add_empty)
                    setOnClickListener { select(NO_NOTE) }
                })
            } else {
                list.adapter = ArrayAdapter(this@WidgetPickerActivity,
                    android.R.layout.simple_list_item_single_choice,
                    notes.map { "${it.title}     ${it.done}/${it.total}" })
                val selection = prefs.getLong("note_$id", NO_NOTE)
                val selected = notes.indexOfFirst { it.id == selection }
                if (selected >= 0) {
                    list.setItemChecked(selected, true)
                    list.setSelection(selected)
                }
                list.setOnItemClickListener { _, _, index, _ -> select(notes[index].id) }
            }
        }
    }
}
