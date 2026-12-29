package com.upkeep.app.core.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * The launcher's handle on the widget. Everything interesting happens in [NextTasksWidget];
 * this exists because Android asks for a `BroadcastReceiver` and nothing here needs to.
 */
class NextTasksWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = NextTasksWidget()
}
