package echo.music.iad1tya.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.SizeF
import android.view.View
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
    val icon = views(context, listen, label = false)
    val views =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        RemoteViews(
          mapOf(SizeF(40f, 40f) to icon, SizeF(40f, 80f) to views(context, listen, label = true))
        )
      } else {
        icon
      }
    manager.updateAppWidget(ids, views)
  }

  /** The name goes under the microphone only where the cell is tall enough for both. */
  private fun views(context: Context, listen: PendingIntent, label: Boolean) =
    RemoteViews(context.packageName, R.layout.widget_voice_request).apply {
      setViewVisibility(R.id.widget_voice_label, if (label) View.VISIBLE else View.GONE)
      setOnClickPendingIntent(R.id.widget_voice_root, listen)
    }
}
