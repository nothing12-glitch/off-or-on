package com.offoron.app.notif

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class OutageAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Відключення світла"
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        OutageNotifier.postNow(context, title, text)
    }

    companion object {
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
    }
}
