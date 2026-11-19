package com.example.zmanim.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import com.example.zmanim.R
import com.example.zmanim.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import java.time.*
import java.time.format.DateTimeFormatter

internal fun widgetZmanRows(context: Context, data: AppData, config: WidgetConfig, place: Place?, now: Instant, openZmanim: Intent): List<WidgetLine> {
    val settings = data.settings
    val profile = data.profile(config.profileId ?: settings.activeProfileId) ?: return emptyList()
    if (place == null) return emptyList()
    val hebrew = settings.labels == LabelLanguage.HEBREW
    val productLocale = settings.productLocale()
    val today = now.atZone(place.zone()).toLocalDate()
    return upcomingWidgetZmanim(data, profile, place, now)
        .map { z ->
            val instant = (z.value as CalculationValue.Time).instant
            WidgetLine(com.example.zmanim.ui.methodLabel(z.id, profile, hebrew),
                (if (instant.atZone(place.zone()).toLocalDate() == today) "" else instant.atZone(place.zone()).format(java.time.format.DateTimeFormatter.ofPattern("EEE", productLocale)) + " · ") +
                TimeFormatting.format(instant, place, settings, android.text.format.DateFormat.is24HourFormat(context), productLocale), openZmanim, instant.toEpochMilli())
        }
}

internal suspend fun renderZmanWidget(context: Context, manager: AppWidgetManager, id: Int, data: AppData) {
    val options = manager.getAppWidgetOptions(id)
    val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
    val height = options.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    val width = options.getInt(if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
    manager.updateAppWidget(id, buildZmanWidget(context, id, data, width, height))
}

internal suspend fun buildZmanWidget(context: Context, id: Int, data: AppData, width: Int, height: Int): RemoteViews {
    val config = data.widgets.find { it.id == id.toString() } ?: WidgetConfig(id.toString(), WidgetKind.ZMANIM)
    val now = Instant.now()
    val place = data.widgetPlace(config)
    val zone = place?.zone() ?: ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val openZmanim = widgetLaunch(context, id, if (place == null) "location" else "zmanim", today)
    val rows = widgetZmanRows(context, data, config, place, now, openZmanim)
    val dark = data.settings.appearance == Appearance.DARK || data.settings.appearance == Appearance.SYSTEM &&
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val locale = data.settings.productLocale()
    val hebrew = locale.language in setOf("he", "iw")
    val accent = Color.parseColor(if (dark) "#8AD8CD" else "#20786C")
    val ink = Color.parseColor(if (dark) "#F5F5F0" else "#172F42")
    val muted = Color.parseColor(if (dark) "#C4D4DE" else "#4C6271")
    val compactList = height < 150
    val list = RemoteViews(context.packageName, R.layout.widget_zman_list)
    val open = PendingIntent.getActivity(context, id, openZmanim, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun rowView(index: Int, row: WidgetLine): RemoteViews {
        val card = RemoteViews(context.packageName, R.layout.widget_zman_row)
        card.setInt(R.id.zman_card, "setBackgroundResource", if (dark) R.drawable.widget_zman_card_dark else R.drawable.widget_zman_card)
        card.setTextViewText(R.id.zman_title, (if (index == 0) "▶ " else "") + row.title)
        card.setInt(R.id.zman_title, "setGravity", if (data.settings.labels == LabelLanguage.HEBREW) Gravity.END else Gravity.START)
        card.setTextColor(R.id.zman_title, ink)
        card.setTextViewText(R.id.zman_time, row.subtitle)
        card.setTextColor(R.id.zman_time, accent)
        card.setTextViewTextSize(R.id.zman_time, android.util.TypedValue.COMPLEX_UNIT_SP, if (index == 0 && !compactList) 17f else 12f)
        card.setViewVisibility(R.id.widget_countdown, if (config.countdown) View.VISIBLE else View.GONE)
        row.targetMillis?.let { target ->
            card.setTextColor(R.id.widget_countdown, accent)
            card.setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime() + target - System.currentTimeMillis(), null, config.countdown)
        }
        return card
    }
    list.setInt(R.id.zman_root, "setBackgroundResource", if (dark) R.drawable.widget_zmanim_background_dark else R.drawable.widget_zmanim_background)
    list.setTextViewText(R.id.zman_header, if (hebrew) "זמנים" else "Zmanim")
    list.setTextViewText(R.id.zman_date, today.format(DateTimeFormatter.ofPattern("d MMM", locale)))
    list.setTextColor(R.id.zman_header, accent)
    list.setTextColor(R.id.zman_date, muted)
    list.setTextColor(R.id.zman_footer, muted)
    list.setTextColor(R.id.zman_empty, ink)
    list.setTextViewText(R.id.zman_empty, if (hebrew) "פתחו את האפליקציה לבחירת מקום וזמנים" else "Open the app to select a location and zmanim")
    list.setViewVisibility(R.id.zman_empty, if (rows.isEmpty()) View.VISIBLE else View.GONE)
    list.setViewVisibility(R.id.zman_rows, if (rows.isEmpty()) View.GONE else View.VISIBLE)
    val clock = TimeFormatting.updatedTime(now, zone, data.settings, android.text.format.DateFormat.is24HourFormat(context), locale)
    val footer = (place?.name?.let { "$it · " } ?: "") + (if (hebrew) "עודכן " else "Updated ") + clock
    list.setTextViewText(R.id.zman_footer, footer + if (place?.isStale(now) == true) (if (hebrew) "\nיש לרענן את מיקום המכשיר" else "\nRefresh device location") else "")
    list.setViewVisibility(R.id.zman_footer, if (compactList) View.GONE else View.VISIBLE)
    list.setOnClickPendingIntent(R.id.zman_root, open)
    list.removeAllViews(R.id.zman_rows)
    if (rows.isNotEmpty()) withContext(Dispatchers.Main.immediate) {
        val density = context.resources.displayMetrics.density
        fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).roundToInt(), View.MeasureSpec.EXACTLY)
        val parent = android.widget.FrameLayout(context)
        val frame = list.apply(context, parent)
        frame.measure(exact(width.takeIf { it > 0 } ?: 180), exact(height.takeIf { it > 0 } ?: 110))
        val area = frame.findViewById<android.widget.LinearLayout>(R.id.zman_rows)
        val rowWidth = View.MeasureSpec.makeMeasureSpec(area.measuredWidth, View.MeasureSpec.EXACTLY)
        var remaining = area.measuredHeight
        for ((index, row) in rows.withIndex()) {
            val card = rowView(index, row)
            val view = card.apply(context, area)
            view.measure(rowWidth, View.MeasureSpec.UNSPECIFIED)
            if (view.measuredHeight > remaining) break
            card.setOnClickPendingIntent(R.id.zman_card, open)
            list.addView(R.id.zman_rows, card)
            remaining -= view.measuredHeight
        }
    }
    return list
}
