package com.example.notes.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.MainActivity
import com.example.R
import com.example.data.NexoDeskDatabase
import com.example.model.notes.NoteModel
import kotlinx.coroutines.runBlocking

object NexoNotesWidgetContract {
    const val EXTRA_WIDGET_ACTION = "nexo_notes_widget_action"
    const val EXTRA_WIDGET_NOTE_ID = "nexo_notes_widget_note_id"

    const val ACTION_OPEN_NOTES = "OPEN_NOTES"
    const val ACTION_OPEN_NOTE = "OPEN_NOTE"
    const val ACTION_NEW_TEXT = "NEW_TEXT"
    const val ACTION_NEW_CHECKLIST = "NEW_CHECKLIST"
    const val ACTION_NEW_DRAWING = "NEW_DRAWING"
    const val ACTION_NEW_PHOTO = "NEW_PHOTO"
    const val ACTION_NEW_AUDIO = "NEW_AUDIO"

    fun buildMainActivityPendingIntent(
        context: Context,
        requestCode: Int,
        actionName: String,
        noteId: String? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WIDGET_ACTION, actionName)
            if (!noteId.isNullOrBlank()) {
                putExtra(EXTRA_WIDGET_NOTE_ID, noteId)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @Suppress("DEPRECATION")
    fun notifyAllWidgetsChanged(context: Context) {
        runCatching {
            val mgr = AppWidgetManager.getInstance(context) ?: return
            val listIds = mgr.getAppWidgetIds(ComponentName(context, NexoNotesListWidgetProvider::class.java))
            if (listIds.isNotEmpty()) {
                mgr.notifyAppWidgetViewDataChanged(listIds, R.id.widget_notes_listview)
                listIds.forEach { id ->
                    NexoNotesListWidgetProvider.updateWidget(context, mgr, id)
                }
            }
            val barIds = mgr.getAppWidgetIds(ComponentName(context, NexoNotesQuickBarWidgetProvider::class.java))
            barIds.forEach { id ->
                NexoNotesQuickBarWidgetProvider.updateWidget(context, mgr, id)
            }
        }
    }
}

class NexoNotesQuickBarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val rv = RemoteViews(context.packageName, R.layout.widget_notes_quick_bar)
            rv.setOnClickPendingIntent(
                R.id.widget_quick_take_note,
                NexoNotesWidgetContract.buildMainActivityPendingIntent(
                    context,
                    90101,
                    NexoNotesWidgetContract.ACTION_NEW_TEXT
                )
            )
            rv.setOnClickPendingIntent(
                R.id.widget_quick_checklist,
                NexoNotesWidgetContract.buildMainActivityPendingIntent(
                    context,
                    90102,
                    NexoNotesWidgetContract.ACTION_NEW_CHECKLIST
                )
            )
            rv.setOnClickPendingIntent(
                R.id.widget_quick_drawing,
                NexoNotesWidgetContract.buildMainActivityPendingIntent(
                    context,
                    90103,
                    NexoNotesWidgetContract.ACTION_NEW_DRAWING
                )
            )
            rv.setOnClickPendingIntent(
                R.id.widget_quick_audio,
                NexoNotesWidgetContract.buildMainActivityPendingIntent(
                    context,
                    90104,
                    NexoNotesWidgetContract.ACTION_NEW_AUDIO
                )
            )
            rv.setOnClickPendingIntent(
                R.id.widget_quick_photo,
                NexoNotesWidgetContract.buildMainActivityPendingIntent(
                    context,
                    90105,
                    NexoNotesWidgetContract.ACTION_NEW_PHOTO
                )
            )
            manager.updateAppWidget(widgetId, rv)
        }
    }
}

class NexoNotesListWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        @Suppress("DEPRECATION")
        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val rv = RemoteViews(context.packageName, R.layout.widget_notes_list)

            rv.setOnClickPendingIntent(
                R.id.widget_list_title,
                NexoNotesWidgetContract.buildMainActivityPendingIntent(
                    context,
                    90201,
                    NexoNotesWidgetContract.ACTION_OPEN_NOTES
                )
            )
            rv.setOnClickPendingIntent(
                R.id.widget_list_add_btn,
                NexoNotesWidgetContract.buildMainActivityPendingIntent(
                    context,
                    90202,
                    NexoNotesWidgetContract.ACTION_NEW_TEXT
                )
            )

            val serviceIntent = Intent(context, NexoNotesListRemoteViewsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            rv.setRemoteAdapter(R.id.widget_notes_listview, serviceIntent)
            rv.setEmptyView(R.id.widget_notes_listview, R.id.widget_list_empty)

            val itemTemplate = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val mutableFlag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val templatePi = PendingIntent.getActivity(context, 90203, itemTemplate, mutableFlag)
            rv.setPendingIntentTemplate(R.id.widget_notes_listview, templatePi)

            manager.updateAppWidget(widgetId, rv)
        }
    }
}

class NexoNotesListRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return NexoNotesRemoteViewsFactory(applicationContext)
    }
}

private class NexoNotesRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var notes: List<NoteModel> = emptyList()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        runBlocking {
            val all = NexoDeskDatabase.getInstance(context).notesDao().getAllNotesSnapshot()
            notes = all.map { it.toModel() }
                .filter { !it.isTrashed && !it.isArchived && !it.isCompletelyEmpty() }
                .sortedWith(
                    compareByDescending<NoteModel> { it.isPinned }
                        .thenBy { it.manualOrder }
                        .thenByDescending { it.updatedAt }
                )
                .take(25)
        }
    }

    override fun onDestroy() {
        notes = emptyList()
    }

    override fun getCount(): Int = notes.size

    override fun getViewAt(position: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_notes_list_item)
        if (position !in notes.indices) return rv
        val note = notes[position]
        val titlePrefix = if (note.isPinned) "📌 " else ""
        rv.setTextViewText(R.id.widget_item_title, titlePrefix + note.effectiveTitle())
        val snippet = note.previewSnippet(maxLines = 2)
        if (snippet.isBlank()) {
            rv.setViewVisibility(R.id.widget_item_snippet, View.GONE)
        } else {
            rv.setViewVisibility(R.id.widget_item_snippet, View.VISIBLE)
            rv.setTextViewText(R.id.widget_item_snippet, snippet)
        }

        val fillIn = Intent().apply {
            putExtra(NexoNotesWidgetContract.EXTRA_WIDGET_ACTION, NexoNotesWidgetContract.ACTION_OPEN_NOTE)
            putExtra(NexoNotesWidgetContract.EXTRA_WIDGET_NOTE_ID, note.id)
        }
        rv.setOnClickFillInIntent(R.id.widget_item_root, fillIn)
        return rv
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = notes.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
