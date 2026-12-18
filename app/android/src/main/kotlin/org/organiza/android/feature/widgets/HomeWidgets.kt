package org.organiza.android.feature.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import org.organiza.android.MainActivity
import org.organiza.android.OrganizaApp
import org.organiza.android.R
import org.organiza.presentation.HomeWidget
import org.organiza.presentation.WidgetItemKind

/**
 * The home screen widgets (ADR-0039), drawn from the core's widget model whenever it changes. They show
 * only what the app shows, and tapping a habit's circle marks it done through the core.
 */
object HomeWidgets {
    @Volatile private var shown: HomeWidget? = null

    /** Main thread. Redraws only when what the widgets show has changed. */
    fun show(context: Context, widget: HomeWidget?) {
        if (widget == null || widget == shown) return
        shown = widget
        render(context)
    }

    fun render(context: Context) {
        val widget = shown ?: return
        val manager = AppWidgetManager.getInstance(context)
        manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java)).forEach { manager.updateAppWidget(it, today(context, widget)) }
        manager.getAppWidgetIds(ComponentName(context, StreakWidget::class.java)).forEach { manager.updateAppWidget(it, streak(context, widget)) }
    }

    internal fun today(context: Context, widget: HomeWidget) = RemoteViews(context.packageName, R.layout.widget_today).apply {
        setTextViewText(R.id.percent, widget.percent)
        setTextViewText(R.id.headline, widget.headline)
        if (widget.heroLine != null) {
            setViewVisibility(R.id.hero, View.VISIBLE)
            setTextViewText(R.id.hero, widget.heroLine)
        } else {
            setViewVisibility(R.id.hero, View.GONE)
        }
        setTextViewText(R.id.footer, listOfNotNull(widget.screenTime, widget.next).joinToString(" · "))
        setOnClickPendingIntent(R.id.root, open(context))
        val items = widget.allItems()
        ROWS.forEachIndexed { index, row ->
            val item = items.getOrNull(index)
            setViewVisibility(row.container, if (item == null) View.GONE else View.VISIBLE)
            if (item == null) return@forEachIndexed
            setTextViewText(row.name, item.title)
            setTextViewText(
                row.tag,
                when (item.kind) {
                    WidgetItemKind.HABIT -> "Habit"
                    WidgetItemKind.DAILY -> "Daily"
                    WidgetItemKind.TODO -> "To-do"
                },
            )
            setTextViewText(row.check, if (item.done) "✓" else "")
            setInt(row.check, "setBackgroundResource", if (item.done) R.drawable.widget_check_done else R.drawable.widget_check_open)
            setContentDescription(row.check, if (item.done) "${item.title}, done" else "Mark ${item.title} done")
            val toggle = Intent(context, TodayWidget::class.java)
                .setAction(TOGGLE)
                .putExtra(KIND, item.kind.name)
                .putExtra(ID, item.id)
                .putExtra(NAME, item.title)
                .putExtra(DONE, !item.done)
            setOnClickPendingIntent(
                row.check,
                PendingIntent.getBroadcast(context, "${item.kind}:${item.id}".hashCode(), toggle, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
            )
        }
    }

    internal fun streak(context: Context, widget: HomeWidget) = RemoteViews(context.packageName, R.layout.widget_streak).apply {
        setTextViewText(R.id.streak, widget.streak.toString())
        setTextViewText(R.id.nudge, widget.nudge)
        setContentDescription(R.id.root, "${widget.streak}-day streak. ${widget.nudge}")
        setOnClickPendingIntent(R.id.root, open(context))
    }

    private fun open(context: Context): PendingIntent =
        PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    internal const val TOGGLE = "org.organiza.widget.TOGGLE"
    internal const val KIND = "kind"
    internal const val ID = "id"
    internal const val NAME = "name"
    internal const val DONE = "done"

    private data class WidgetRowIds(val container: Int, val name: Int, val tag: Int, val check: Int)

    private val ROWS = listOf(
        WidgetRowIds(R.id.row0, R.id.name0, R.id.tag0, R.id.check0),
        WidgetRowIds(R.id.row1, R.id.name1, R.id.tag1, R.id.check1),
        WidgetRowIds(R.id.row2, R.id.name2, R.id.tag2, R.id.check2),
        WidgetRowIds(R.id.row3, R.id.name3, R.id.tag3, R.id.check3),
        WidgetRowIds(R.id.row4, R.id.name4, R.id.tag4, R.id.check4),
        WidgetRowIds(R.id.row5, R.id.name5, R.id.tag5, R.id.check5),
        WidgetRowIds(R.id.row6, R.id.name6, R.id.tag6, R.id.check6),
        WidgetRowIds(R.id.row7, R.id.name7, R.id.tag7, R.id.check7),
    )
}

/** The large widget. A new widget asks the core for a fresh snapshot, which draws it. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        HomeWidgets.render(context)
        OrganizaApp.from(context).core.requestUiRefresh()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == HomeWidgets.TOGGLE) {
            val core = OrganizaApp.from(context).core
            val kind = intent.getStringExtra(HomeWidgets.KIND)?.let { runCatching { WidgetItemKind.valueOf(it) }.getOrNull() } ?: WidgetItemKind.HABIT
            val id = intent.getStringExtra(HomeWidgets.ID).orEmpty()
            val name = intent.getStringExtra(HomeWidgets.NAME).orEmpty()
            val done = intent.getBooleanExtra(HomeWidgets.DONE, true)
            when (kind) {
                WidgetItemKind.HABIT -> if (name.isNotEmpty()) core.markHabit(name, done)
                WidgetItemKind.DAILY -> if (id.isNotEmpty()) core.game.daily(id, done)
                WidgetItemKind.TODO -> if (id.isNotEmpty()) core.game.complete(id)
            }
            return
        }
        super.onReceive(context, intent)
    }
}

/** The small streak widget. */
class StreakWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        HomeWidgets.render(context)
        OrganizaApp.from(context).core.requestUiRefresh()
    }
}
