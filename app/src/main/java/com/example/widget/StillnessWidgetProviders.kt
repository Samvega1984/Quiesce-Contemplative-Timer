package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

abstract class BaseStillnessWidgetProvider(
    private val defaultMode: WidgetDisplayMode,
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for (id in appWidgetIds) {
                    StillnessWidgetUpdater.updateSingleBlocking(
                        context = context,
                        appWidgetId = id,
                        defaultMode = defaultMode,
                        providerClass = this@BaseStillnessWidgetProvider::class.java,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                StillnessWidgetUpdater.updateSingleBlocking(
                    context = context,
                    appWidgetId = appWidgetId,
                    defaultMode = defaultMode,
                    providerClass = this@BaseStillnessWidgetProvider::class.java,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == StillnessWidgetUpdater.ACTION_NEXT_QUOTE) {
            val appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    WidgetPrefsStore.incrementQuoteOffset(context, appWidgetId)
                    StillnessWidgetUpdater.updateSingleBlocking(
                        context = context,
                        appWidgetId = appWidgetId,
                        defaultMode = defaultMode,
                        providerClass = this@BaseStillnessWidgetProvider::class.java,
                    )
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { WidgetPrefsStore.remove(context, it) }
    }
}

class StillnessCompactWidgetProvider : BaseStillnessWidgetProvider(WidgetDisplayMode.AUTO)

class StillnessQuoteWidgetProvider : BaseStillnessWidgetProvider(WidgetDisplayMode.QUOTE)
