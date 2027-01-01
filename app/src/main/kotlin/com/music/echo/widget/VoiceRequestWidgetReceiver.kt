package echo.music.iad1tya.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import echo.music.iad1tya.R
import echo.music.iad1tya.voice.VoiceRequestActivity

/** A microphone on the home screen: tap it, say a song and it plays. */
class VoiceRequestWidgetReceiver : AppWidgetProvider() {
  override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
    val listen =
      PendingIntent.getActivity(
        context,
        0,
        Intent(context, VoiceRequestActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val views = RemoteViews(context.packageName, R.layout.widget_voice_request)
    views.setOnClickPendingIntent(R.id.widget_voice_root, listen)
    manager.updateAppWidget(ids, views)
  }
}
