package com.gagan.growth.widget

import android.content.Context
import android.content.Intent

object WidgetUpdater {
    fun refresh(context: Context) {
        val intent = Intent(context, HeatmapWidgetProvider::class.java).apply {
            action = HeatmapWidgetProvider.ACTION_REFRESH
        }
        context.sendBroadcast(intent)
    }
}
